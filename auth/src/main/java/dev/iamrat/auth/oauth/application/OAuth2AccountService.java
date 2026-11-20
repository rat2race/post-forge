package dev.iamrat.auth.oauth.application;

import dev.iamrat.auth.account.application.AccountCommandService;
import dev.iamrat.auth.account.application.AccountQueryService;
import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.auth.support.normalizer.EmailNormalizer;
import dev.iamrat.core.global.exception.CustomException;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Service
public class OAuth2AccountService {
    private final AccountQueryService accountQueryService;
    private final AccountCommandService accountCommandService;

    public Account getOrCreateAccount(String provider, OAuth2UserProfile userProfile) {
        String providerId = userProfile.getId();

        return accountQueryService.findByProviderAndProviderId(provider, providerId)
            .orElseGet(() -> createOrFindAfterConcurrentCreate(provider, providerId, userProfile));
    }

    private Account createOrFindAfterConcurrentCreate(
        String provider,
        String providerId,
        OAuth2UserProfile userProfile
    ) {
        String email = userProfile.getEmail();
        if (email == null || email.isBlank()) {
            throw new CustomException(AuthErrorCode.OAUTH_EMAIL_REQUIRED);
        }
        if (accountQueryService.existsByEmail(EmailNormalizer.normalize(email))) {
            throw new CustomException(AuthErrorCode.OAUTH_EMAIL_ALREADY_REGISTERED);
        }

        try {
            return accountCommandService.createOAuthAccount(
                provider,
                providerId,
                email,
                generateUniqueNickname()
            );
        } catch (DataIntegrityViolationException exception) {
            return accountQueryService.findByProviderAndProviderId(provider, providerId)
                .orElseThrow(() -> exception);
        }
    }

    private String generateUniqueNickname() {
        for (int i = 0; i < 10; i++) {
            String nickname = "user_" + UUID.randomUUID().toString().substring(0, 8);
            if (!accountQueryService.existsByNickname(nickname)) {
                return nickname;
            }
        }
        return "user_" + System.currentTimeMillis() + ThreadLocalRandom.current().nextInt(100);
    }
}
