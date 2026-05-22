package dev.iamrat.auth.token.provider;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.auth.security.dto.AuthenticatedAccount;
import dev.iamrat.auth.account.entity.Account;
import dev.iamrat.auth.account.service.AccountService;
import dev.iamrat.auth.token.dto.JwtResponse;
import dev.iamrat.auth.token.service.JwtService;
import io.jsonwebtoken.Claims;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtProvider {
    private final JwtService jwtService;
    private final AccountService accountService;

    public JwtResponse createToken(Long accountId, Collection<? extends GrantedAuthority> authorities) {
        String accessToken = jwtService.generateAccessToken(accountId, authorities);
        String refreshToken = jwtService.generateRefreshToken(accountId);

        jwtService.saveRefreshToken(accountId, refreshToken);

        return JwtResponse.builder()
            .grantType("Bearer")
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .build();
    }

    public JwtResponse reissueToken(String refreshToken) {
        Long accountId = parseAccountId(jwtService.parseClaims(refreshToken).getSubject());

        jwtService.validateRefreshToken(accountId, refreshToken);

        Account account = accountService.findWithRolesById(accountId);
        if (!account.isActive()) {
            throw new CustomException(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        }

        String newAccessToken = jwtService.generateAccessToken(accountId, account.getAuthorities());
        String newRefreshToken = jwtService.generateRefreshToken(accountId);

        jwtService.saveRefreshToken(accountId, newRefreshToken);
        
        return JwtResponse.builder()
            .grantType("Bearer")
            .accessToken(newAccessToken)
            .refreshToken(newRefreshToken)
            .build();
    }
    
    public void deleteToken(Long accountId) {
        jwtService.deleteRefreshToken(accountId);
    }
    
    public Authentication resolveAuthentication(String token) {
        Claims claims = jwtService.parseClaims(token);
        Long accountId = parseAccountId(claims.getSubject());
        Collection<? extends GrantedAuthority> authorities = parseAuthorities(claims);
 
        log.debug("[JWT] Authentication 생성 성공 - accountId={}, authorities={}", accountId, authorities);
        
        return UsernamePasswordAuthenticationToken.authenticated(
            new AuthenticatedAccount(accountId), null, authorities
        );
    }
    
    private Collection<? extends GrantedAuthority> parseAuthorities(Claims claims) {
        List<?> rawRoles = claims.get("roles", List.class);
        
        return rawRoles != null
            ? rawRoles.stream()
                .map(role -> new SimpleGrantedAuthority(String.valueOf(role)))
                .collect(Collectors.toList())
            : Collections.emptyList();
    }

    private Long parseAccountId(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException e) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
    }
}
