package dev.iamrat.auth.account.application;

public interface BlockedAccountStore {

    void block(Long accountId);

    void unblock(Long accountId);

    boolean isBlocked(Long accountId);
}
