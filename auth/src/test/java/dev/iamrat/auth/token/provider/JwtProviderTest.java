package dev.iamrat.auth.token.provider;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.auth.account.entity.Account;
import dev.iamrat.auth.account.entity.AccountStatus;
import dev.iamrat.auth.account.entity.Role;
import dev.iamrat.auth.account.service.AccountService;
import dev.iamrat.auth.security.dto.AuthenticatedAccount;
import dev.iamrat.auth.token.dto.JwtResponse;
import dev.iamrat.auth.token.service.JwtService;
import dev.iamrat.core.global.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class JwtProviderTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private JwtProvider jwtProvider;

    private static final Long ACCOUNT_ID = 1L;
    private static final String USERNAME = "testuser1";

    @Nested
    @DisplayName("토큰 생성")
    class CreateToken {

        @Test
        @DisplayName("사용자 식별자와 권한으로 토큰을 생성한다")
        void createToken_validUserContext_returnsJwtResponse() {
            given(jwtService.generateAccessToken(any(), any())).willReturn("access-token");
            given(jwtService.generateRefreshToken(any())).willReturn("refresh-token");

            JwtResponse result = jwtProvider.createToken(
                ACCOUNT_ID,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
            );

            assertThat(result.grantType()).isEqualTo("Bearer");
            assertThat(result.accessToken()).isEqualTo("access-token");
            assertThat(result.refreshToken()).isEqualTo("refresh-token");
            verify(jwtService).generateAccessToken(
                eq(ACCOUNT_ID),
                eq(List.of(new SimpleGrantedAuthority("ROLE_USER")))
            );
            verify(jwtService).generateRefreshToken(eq(ACCOUNT_ID));
            verify(jwtService).saveRefreshToken(eq(ACCOUNT_ID), eq("refresh-token"));
        }
    }

    @Nested
    @DisplayName("토큰 재발급")
    class ReissueToken {

        @Test
        @DisplayName("유효한 리프레시 토큰이면 새 토큰을 발급한다")
        void reissueToken_validRefreshToken_returnsJwtResponse() {
            Claims claims = mock(Claims.class);
            given(claims.getSubject()).willReturn(String.valueOf(ACCOUNT_ID));
            given(jwtService.parseClaims("old-refresh-token")).willReturn(claims);

            doNothing().when(jwtService).validateRefreshToken(ACCOUNT_ID, "old-refresh-token");

            Account account = Account.builder()
                .id(ACCOUNT_ID)
                .username(USERNAME)
                .email("test@test.com")
                .nickname("tester")
                .roles(Set.of(Role.USER))
                .build();

            given(accountService.findWithRolesById(ACCOUNT_ID)).willReturn(account);

            given(jwtService.generateAccessToken(eq(ACCOUNT_ID), any())).willReturn("new-access-token");
            given(jwtService.generateRefreshToken(ACCOUNT_ID)).willReturn("new-refresh-token");

            JwtResponse result = jwtProvider.reissueToken("old-refresh-token");

            assertThat(result.grantType()).isEqualTo("Bearer");
            assertThat(result.accessToken()).isEqualTo("new-access-token");
            assertThat(result.refreshToken()).isEqualTo("new-refresh-token");
            verify(jwtService).saveRefreshToken(eq(ACCOUNT_ID), eq("new-refresh-token"));
        }

        @Test
        @DisplayName("저장된 토큰과 다르면 INVALID_TOKEN 예외를 던진다")
        void reissueToken_tokenMismatch_throwsInvalidToken() {
            Claims claims = mock(Claims.class);
            given(claims.getSubject()).willReturn(String.valueOf(ACCOUNT_ID));
            given(jwtService.parseClaims("wrong-refresh-token")).willReturn(claims);

            doThrow(new CustomException(AuthErrorCode.INVALID_TOKEN))
                .when(jwtService).validateRefreshToken(ACCOUNT_ID, "wrong-refresh-token");

            assertThatThrownBy(() -> jwtProvider.reissueToken("wrong-refresh-token"))
                .isInstanceOf(CustomException.class)
                .satisfies(exception ->
                    assertThat(((CustomException) exception).getErrorCode()).isEqualTo(AuthErrorCode.INVALID_TOKEN));
        }

        @Test
        @DisplayName("비활성 계정이면 리프레시 토큰으로 새 토큰을 발급하지 않는다")
        void reissueToken_inactiveAccount_throwsAccountNotActive() {
            Claims claims = mock(Claims.class);
            given(claims.getSubject()).willReturn(String.valueOf(ACCOUNT_ID));
            given(jwtService.parseClaims("old-refresh-token")).willReturn(claims);

            doNothing().when(jwtService).validateRefreshToken(ACCOUNT_ID, "old-refresh-token");

            Account account = Account.builder()
                .id(ACCOUNT_ID)
                .username(USERNAME)
                .email("test@test.com")
                .nickname("tester")
                .status(AccountStatus.SUSPENDED)
                .roles(Set.of(Role.USER))
                .build();

            given(accountService.findWithRolesById(ACCOUNT_ID)).willReturn(account);

            assertThatThrownBy(() -> jwtProvider.reissueToken("old-refresh-token"))
                .isInstanceOf(CustomException.class)
                .satisfies(exception ->
                    assertThat(((CustomException) exception).getErrorCode()).isEqualTo(AuthErrorCode.ACCOUNT_NOT_ACTIVE));

            verify(jwtService, never()).generateAccessToken(any(), any());
            verify(jwtService, never()).generateRefreshToken(any());
        }

        @Test
        @DisplayName("파싱에 실패하면 INVALID_TOKEN 예외를 던진다")
        void reissueToken_parsingFails_throwsInvalidToken() {
            given(jwtService.parseClaims("malformed-token"))
                .willThrow(new CustomException(AuthErrorCode.INVALID_TOKEN));

            assertThatThrownBy(() -> jwtProvider.reissueToken("malformed-token"))
                .isInstanceOf(CustomException.class)
                .satisfies(exception ->
                    assertThat(((CustomException) exception).getErrorCode()).isEqualTo(AuthErrorCode.INVALID_TOKEN));
        }
    }

    @Nested
    @DisplayName("토큰 삭제")
    class DeleteToken {

        @Test
        @DisplayName("accountId로 리프레시 토큰을 삭제한다")
        void deleteToken_accountIdProvided_deletesRefreshToken() {
            jwtProvider.deleteToken(ACCOUNT_ID);

            verify(jwtService).deleteRefreshToken(eq(ACCOUNT_ID));
        }
    }

    @Nested
    @DisplayName("Authentication 파서")
    class ResolveAuthentication {

        @Test
        @DisplayName("유효한 토큰이면 Authentication을 반환한다")
        void resolveAuthentication_validToken_returnsAuthentication() {
            Claims claims = mock(Claims.class);
            given(claims.getSubject()).willReturn(String.valueOf(ACCOUNT_ID));
            given(claims.get("roles", List.class)).willReturn(List.of("ROLE_USER"));
            given(jwtService.parseClaims("valid-token")).willReturn(claims);

            Authentication result = jwtProvider.resolveAuthentication("valid-token");

            assertThat(result.getName()).isEqualTo(String.valueOf(ACCOUNT_ID));
            assertThat(result.getAuthorities()).hasSize(1);
            assertThat(result.getAuthorities().iterator().next().getAuthority()).isEqualTo("ROLE_USER");
            assertThat(result.getCredentials()).isNull();
            assertThat(result.getPrincipal()).isInstanceOf(AuthenticatedAccount.class);

            UserPrincipal principal = (UserPrincipal) result.getPrincipal();
            assertThat(principal.getAccountId()).isEqualTo(ACCOUNT_ID);
        }

        @Test
        @DisplayName("subject가 빈 값이면 예외가 발생한다")
        void resolveAuthentication_blankSubject_throwsInvalidToken() {
            Claims claims = mock(Claims.class);
            given(claims.getSubject()).willReturn("");
            given(jwtService.parseClaims("token-without-subject")).willReturn(claims);

            assertThatThrownBy(() -> jwtProvider.resolveAuthentication("token-without-subject"))
                .isInstanceOf(CustomException.class)
                .satisfies(exception ->
                    assertThat(((CustomException) exception).getErrorCode())
                        .isEqualTo(AuthErrorCode.INVALID_TOKEN));
        }
    }
}
