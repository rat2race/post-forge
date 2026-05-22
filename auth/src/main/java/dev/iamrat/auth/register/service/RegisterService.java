package dev.iamrat.auth.register.service;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.auth.email.service.EmailVerificationService;
import dev.iamrat.auth.support.normalizer.EmailNormalizer;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.auth.account.entity.Account;
import dev.iamrat.auth.account.service.AccountService;
import dev.iamrat.auth.register.dto.RegisterRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RegisterService {
    private final AccountService accountService;
    private final EmailVerificationService emailVerificationService;

    @Transactional
    public Long register(RegisterRequest request) {
        String normalizedEmail = EmailNormalizer.normalize(request.email());

        if (!emailVerificationService.isEmailVerified(normalizedEmail)) {
            throw new CustomException(AuthErrorCode.EMAIL_NOT_VERIFIED);
        }

        if (accountService.existsByUsername(request.username())) {
            throw new CustomException(AuthErrorCode.DUPLICATE_USERNAME);
        }

        if (accountService.existsByNickname(request.nickname())) {
            throw new CustomException(AuthErrorCode.DUPLICATE_NICKNAME);
        }

        Account account = accountService.createGeneralAccount(
            request.username(),
            request.password(),
            normalizedEmail,
            request.nickname()
        );

        emailVerificationService.removeVerifiedEmail(normalizedEmail);

        return account.getId();
    }
}
