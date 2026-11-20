package dev.iamrat.auth.account.application;

/**
 * 정지된 계정의 표시. 이미 발급된 access token은 만료까지 서명이 유효하므로, 정지 직후의 요청은 이 표시로 막는다.
 */
public interface BlockedAccountStore {

    void block(Long accountId);

    void unblock(Long accountId);

    boolean isBlocked(Long accountId);
}
