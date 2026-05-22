package dev.iamrat.auth.account.adapter;

import dev.iamrat.auth.account.entity.Account;
import dev.iamrat.auth.account.repository.AccountRepository;
import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.core.account.AccountProfile;
import dev.iamrat.core.account.AccountProfileReader;
import dev.iamrat.core.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AuthAccountProfileReader implements AccountProfileReader {

    private final AccountRepository accountRepository;

    @Override
    @Transactional(readOnly = true)
    public AccountProfile getProfile(Long accountId) {
        Account account = accountRepository.findById(accountId)
            .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));

        if (!account.isActive()) {
            throw new CustomException(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        }

        return new AccountProfile(account.getId(), account.getNickname());
    }
}
