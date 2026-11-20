package dev.iamrat.auth.token.infrastructure.redis;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.auth.token.application.RefreshTokenStore;
import dev.iamrat.auth.token.application.TokenLifetimeSettings;
import dev.iamrat.core.global.exception.CustomException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RefreshTokenRepository implements RefreshTokenStore {
    private static final DefaultRedisScript<Long> ROTATE = new DefaultRedisScript<>(
        "if redis.call('GET', KEYS[1]) == ARGV[1] then "
            + "redis.call('SET', KEYS[1], ARGV[2], 'EX', ARGV[3]) return 1 "
            + "end return 0",
        Long.class);

    private final TokenLifetimeSettings tokenLifetimeSettings;
    private final RedisTemplate<String, String> redisTemplate;

    @Override
    public void validate(Long accountId, String requestToken) {
        String storedToken = redisTemplate.opsForValue().get(RefreshTokenRedisKeys.refreshTokenKey(accountId));
        if (storedToken == null) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }

        byte[] stored = storedToken.getBytes(StandardCharsets.UTF_8);
        byte[] request = requestToken.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(stored, request)) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
    }

    @Override
    public void save(Long accountId, String refreshToken) {
        redisTemplate.opsForValue().set(
            RefreshTokenRedisKeys.refreshTokenKey(accountId),
            refreshToken,
            Duration.ofDays(tokenLifetimeSettings.refreshTokenValidityDays())
        );
    }

    @Override
    public void rotate(Long accountId, String currentToken, String newToken) {
        Long rotated = redisTemplate.execute(
            ROTATE,
            List.of(RefreshTokenRedisKeys.refreshTokenKey(accountId)),
            currentToken,
            newToken,
            Long.toString(Duration.ofDays(tokenLifetimeSettings.refreshTokenValidityDays()).toSeconds())
        );
        if (rotated == null || rotated != 1L) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
    }

    @Override
    public void delete(Long accountId) {
        redisTemplate.delete(RefreshTokenRedisKeys.refreshTokenKey(accountId));
    }
}
