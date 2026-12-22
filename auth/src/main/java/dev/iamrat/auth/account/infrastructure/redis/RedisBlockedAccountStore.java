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
