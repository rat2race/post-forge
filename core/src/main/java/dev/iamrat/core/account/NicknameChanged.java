package dev.iamrat.core.account;

/**
 * 계정 닉네임이 바뀌었다는 알림. 닉네임을 복사해 둔 모듈이 같은 트랜잭션에서 복사본을 고친다.
 */
public record NicknameChanged(Long accountId, String nickname) {
}
