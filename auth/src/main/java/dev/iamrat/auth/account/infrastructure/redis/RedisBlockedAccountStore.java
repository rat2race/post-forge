package dev.iamrat.auth.account.infrastructure.redis;

import dev.iamrat.auth.account.application.BlockedAccountStore;
import dev.iamrat.auth.token.application.TokenLifetimeSettings;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RedisBlockedAccountStore implements BlockedAccountStore {
    private static final String KEY_PREFIX = "account:blocked:";

    private final TokenLifetimeSettings tokenLifetimeSettings;
    private final RedisTemplate<String, String> redisTemplate;

    // access token 수명만큼만 둔다. 그 뒤에는 정지 전에 발급된 토큰이 모두 만료되고, 새 토큰은 로그인·재발급의 계정 상태 확인이 막는다.
    @Override
    public void block(Long accountId) {
        redisTemplate.opsForValue().set(
            KEY_PREFIX + accountId,
            "1",
            Duration.ofMinutes(tokenLifetimeSettings.accessTokenValidityMinutes())
        );
    }

    @Override
    public void unblock(Long accountId) {
        redisTemplate.delete(KEY_PREFIX + accountId);
    }

    @Override
    public boolean isBlocked(Long accountId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(KEY_PREFIX + accountId));
    }
}
