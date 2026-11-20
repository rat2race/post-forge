package dev.iamrat.auth.account.domain;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.core.global.exception.CustomException;

public class AccountPolicy {

    public boolean isActive(Account account) {
        return account.isActive();
    }

    public void requireActive(Account account) {
        if (!isActive(account)) {
            throw new CustomException(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        }
    }

    public void requireLocalAccount(Account account) {
        if (!account.isLocalAccount()) {
            throw new CustomException(AuthErrorCode.OAUTH_PASSWORD_UPDATE_NOT_ALLOWED);
        }
    }

    public void requireAssignableStatus(AccountStatus status) {
        if (status != AccountStatus.ACTIVE && status != AccountStatus.SUSPENDED) {
            throw new CustomException(AuthErrorCode.INVALID_ACCOUNT_STATUS);
        }
    }
}
