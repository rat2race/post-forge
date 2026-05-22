package dev.iamrat.core.global.security;

import java.security.Principal;

public interface UserPrincipal extends Principal {
    Long getAccountId();

    @Override
    default String getName() {
        return String.valueOf(getAccountId());
    }
}
