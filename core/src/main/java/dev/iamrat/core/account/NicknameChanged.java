package dev.iamrat.core.account;

/**
 * 계정 닉네임이 바뀌었다는 알림. 계정 트랜잭션이 커밋된 뒤 {@link #TOPIC}으로 나가고, 닉네임을 복사해 둔 모듈이 받아 복사본을 고친다.
 */
public record NicknameChanged(Long accountId, String nickname) {
    public static final String TOPIC = "account-nickname-changed";
}
