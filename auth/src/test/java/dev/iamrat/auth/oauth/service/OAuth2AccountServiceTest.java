package dev.iamrat.auth.oauth.service;

import dev.iamrat.auth.account.entity.Account;
import dev.iamrat.auth.account.entity.Role;
import dev.iamrat.auth.account.repository.AccountRepository;
import dev.iamrat.auth.account.service.AccountService;
import dev.iamrat.auth.oauth.dto.OAuth2UserInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class OAuth2AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AccountService accountService;

    @Mock
    private OAuth2UserInfo oAuth2UserInfo;

    @InjectMocks
    private OAuth2AccountService oAuth2AccountService;

    @Test
    @DisplayName("기존 계정이면 생성하지 않고 기존 계정을 반환한다")
    void getOrCreateAccount_existingAccount_returnsExistingAccount() {
        Account created = account("user-uuid-123", "tester");
        given(oAuth2UserInfo.getId()).willReturn("google-user-123");
        given(accountRepository.findByProviderAndProviderId("GOOGLE", "google-user-123"))
            .willReturn(Optional.of(created));

        Account result = oAuth2AccountService.getOrCreateAccount("GOOGLE", oAuth2UserInfo);

        assertThat(result).isEqualTo(created);
        verify(accountService, never()).createOAuthAccount(
            anyString(), anyString(), anyString(), anyString()
        );
    }

    @Test
    @DisplayName("신규 계정이면 닉네임을 생성해 계정을 만든다")
    void getOrCreateAccount_newAccount_createsAccount() {
        given(oAuth2UserInfo.getId()).willReturn("google-user-123");
        given(oAuth2UserInfo.getEmail()).willReturn("test@gmail.com");
        given(accountRepository.findByProviderAndProviderId("GOOGLE", "google-user-123"))
            .willReturn(Optional.empty());
        given(accountRepository.existsByNickname(anyString())).willReturn(false);

        Account created = account("new-user-123", "newTester");
        given(accountService.createOAuthAccount(anyString(), anyString(), anyString(), anyString()))
            .willReturn(created);

        Account result = oAuth2AccountService.getOrCreateAccount("GOOGLE", oAuth2UserInfo);

        assertThat(result).isEqualTo(created);

        ArgumentCaptor<String> nicknameCaptor = ArgumentCaptor.forClass(String.class);
        verify(accountService).createOAuthAccount(
            eq("GOOGLE"),
            eq("google-user-123"),
            eq("test@gmail.com"),
            nicknameCaptor.capture()
        );

        assertThat(nicknameCaptor.getValue())
            .startsWith("user_")
            .hasSizeLessThan(20);
    }

    @Test
    @DisplayName("동시 OAuth 계정 생성 충돌이면 이미 생성된 계정을 다시 조회해 반환한다")
    void getOrCreateAccount_concurrentCreateConflict_returnsExistingAccount() {
        given(oAuth2UserInfo.getId()).willReturn("google-user-123");
        given(oAuth2UserInfo.getEmail()).willReturn("test@gmail.com");
        Account createdByConcurrentRequest = account("concurrent-user-123", "concurrentTester");
        given(accountRepository.findByProviderAndProviderId("GOOGLE", "google-user-123"))
            .willReturn(Optional.empty(), Optional.of(createdByConcurrentRequest));
        given(accountRepository.existsByNickname(anyString())).willReturn(false);
        given(accountService.createOAuthAccount(anyString(), anyString(), anyString(), anyString()))
            .willThrow(new DataIntegrityViolationException("duplicate provider identity"));

        Account result = oAuth2AccountService.getOrCreateAccount("GOOGLE", oAuth2UserInfo);

        assertThat(result).isEqualTo(createdByConcurrentRequest);
        verify(accountRepository, times(2)).findByProviderAndProviderId("GOOGLE", "google-user-123");
    }

    @Test
    @DisplayName("OAuth 생성 실패 후 같은 provider identity 계정이 없으면 원래 무결성 예외를 유지한다")
    void getOrCreateAccount_integrityViolationWithoutConcurrentAccount_rethrows() {
        given(oAuth2UserInfo.getId()).willReturn("google-user-123");
        given(oAuth2UserInfo.getEmail()).willReturn("test@gmail.com");
        given(accountRepository.findByProviderAndProviderId("GOOGLE", "google-user-123"))
            .willReturn(Optional.empty(), Optional.empty());
        given(accountRepository.existsByNickname(anyString())).willReturn(false);
        DataIntegrityViolationException exception =
            new DataIntegrityViolationException("duplicate nickname");
        given(accountService.createOAuthAccount(anyString(), anyString(), anyString(), anyString()))
            .willThrow(exception);

        assertThatThrownBy(() -> oAuth2AccountService.getOrCreateAccount("GOOGLE", oAuth2UserInfo))
            .isSameAs(exception);
    }

    private Account account(String username, String nickname) {
        Account account = Account.builder()
            .username(username)
            .nickname(nickname)
            .email(username + "@test.com")
            .provider("GOOGLE")
            .providerId("google-user-123")
            .build();
        account.addRole(Role.USER);
        return account;
    }
}
