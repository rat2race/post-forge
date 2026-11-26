package dev.iamrat.board.view.infrastructure.redis;

public final class ViewCountRedisKeys {
    public static final String VIEW_GUARD_PREFIX = "post:viewed:";

    private ViewCountRedisKeys() {
    }

    public static String viewGuardKey(Long postId, Long accountId) {
        return VIEW_GUARD_PREFIX + postId + ":" + accountId;
    }
}
