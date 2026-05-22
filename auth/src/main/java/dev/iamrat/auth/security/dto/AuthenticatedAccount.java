package dev.iamrat.auth.security.dto;

import dev.iamrat.core.global.security.UserPrincipal;

public record AuthenticatedAccount(Long accountId) implements UserPrincipal {
    @Override
    public Long getAccountId() {
        return accountId;
    }
}
