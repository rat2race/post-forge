package dev.iamrat.auth.login.support;

import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoginAttemptGuard {

    private final RedisTemplate<String, String> redisTemplate;
    private final LoginProtectionProperties properties;

    public void guard(String username, String clientIp) {
        if (!properties.isEnabled() || isBlank(username)) {
            return;
        }

        try {
            String normalizedUsername = normalize(username);
            String lockKey = lockKey(normalizedUsername);
            if (redisTemplate.hasKey(lockKey)) {
                throw new CustomException(CommonErrorCode.TOO_MANY_REQUESTS);
            }

            incrementWithinLimit(
                usernameRateKey(normalizedUsername),
                properties.getRateLimitWindowSeconds(),
                properties.getUserLimitPerWindow()
            );

            if (!isBlank(clientIp)) {
                incrementWithinLimit(
                    ipRateKey(clientIp),
                    properties.getRateLimitWindowSeconds(),
                    properties.getIpLimitPerWindow()
                );
            }
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.warn("로그인 요청 가드 우회: username={} clientIp={}", username, clientIp, e);
        }
    }

    public void recordFailure(String username) {
        if (!properties.isEnabled() || isBlank(username)) {
            return;
        }

        try {
            String normalizedUsername = normalize(username);
            Long failures = incrementWithExpiry(
                failureKey(normalizedUsername),
                properties.getFailureWindowSeconds()
            );

            if (failures != null && failures >= properties.getFailureLimit()) {
                redisTemplate.opsForValue()
                    .set(lockKey(normalizedUsername), "1", properties.getLockSeconds(), TimeUnit.SECONDS);
                throw new CustomException(CommonErrorCode.TOO_MANY_REQUESTS);
            }
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.warn("로그인 실패 기록 우회: username={}", username, e);
        }
    }

    public void clearFailure(String username) {
        if (!properties.isEnabled() || isBlank(username)) {
            return;
        }

        try {
            String normalizedUsername = normalize(username);
            redisTemplate.delete(List.of(failureKey(normalizedUsername), lockKey(normalizedUsername)));
        } catch (Exception e) {
            log.warn("로그인 실패 기록 초기화 우회: username={}", username, e);
        }
    }

    private void incrementWithinLimit(String key, long windowSeconds, long limit) {
        Long count = incrementWithExpiry(key, windowSeconds);
        if (count != null && count > limit) {
            throw new CustomException(CommonErrorCode.TOO_MANY_REQUESTS);
        }
    }

    private Long incrementWithExpiry(String key, long windowSeconds) {
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, windowSeconds, TimeUnit.SECONDS);
        }
        return count;
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String usernameRateKey(String normalizedUsername) {
        return "auth:login:rate:user:" + normalizedUsername;
    }

    private String ipRateKey(String clientIp) {
        return "auth:login:rate:ip:" + clientIp;
    }

    private String failureKey(String normalizedUsername) {
        return "auth:login:fail:" + normalizedUsername;
    }

    private String lockKey(String normalizedUsername) {
        return "auth:login:lock:" + normalizedUsername;
    }
}
