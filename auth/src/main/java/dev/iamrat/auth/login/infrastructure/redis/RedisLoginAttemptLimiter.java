package dev.iamrat.auth.login.infrastructure.redis;

import dev.iamrat.auth.login.application.LoginAttemptDecision;
import dev.iamrat.auth.login.application.LoginAttemptEvaluation;
import dev.iamrat.auth.login.application.LoginAttemptLimiter;
import dev.iamrat.auth.login.application.LoginFailureDecision;
import dev.iamrat.support.redis.RedisGuardOperations;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RedisLoginAttemptLimiter implements LoginAttemptLimiter {
    private final RedisGuardOperations redisGuardOperations;

    @Override
    public LoginAttemptDecision evaluate(LoginAttemptEvaluation evaluation) {
        String username = evaluation.normalizedUsername();
        String clientIp = evaluation.clientIp();
        if (isLocked(username, clientIp)) {
            return LoginAttemptDecision.LOCKED;
        }

        Long userRate = redisGuardOperations.incrementWithExpiry(
            RedisLoginAttemptKeys.rateKey(username, clientIp),
            evaluation.windowSeconds()
        );

        if (exceeds(userRate, evaluation.userLimit())) {
            return LoginAttemptDecision.USER_RATE_LIMITED;
        }

        if (!isBlank(clientIp)) {
            Long ipRate = redisGuardOperations.incrementWithExpiry(
                RedisLoginAttemptKeys.ipRateKey(clientIp),
                evaluation.windowSeconds()
            );
            if (exceeds(ipRate, evaluation.ipLimit())) {
                return LoginAttemptDecision.IP_RATE_LIMITED;
            }
        }

        LoginAttemptDecision fromThisIp = countAttempt(
            RedisLoginAttemptKeys.failureKey(username, clientIp),
            RedisLoginAttemptKeys.lockKey(username, clientIp),
            evaluation.failureLimit(),
            evaluation
        );
        if (fromThisIp != LoginAttemptDecision.ALLOWED) {
            return fromThisIp;
        }

        return countAttempt(
            RedisLoginAttemptKeys.accountFailureKey(username),
            RedisLoginAttemptKeys.accountLockKey(username),
            evaluation.accountFailureLimit(),
            evaluation
        );
    }

    private LoginAttemptDecision countAttempt(String failureKey, String lockKey, long limit, LoginAttemptEvaluation evaluation) {
        Long attempts = redisGuardOperations.incrementWithExpiry(failureKey, evaluation.failureWindowSeconds());
        if (attempts == null || attempts < limit) {
            return LoginAttemptDecision.ALLOWED;
        }

        redisGuardOperations.mark(lockKey, evaluation.lockSeconds());
        return attempts == limit ? LoginAttemptDecision.ALLOWED : LoginAttemptDecision.LOCKED;
    }

    @Override
    public LoginFailureDecision recordFailure(String normalizedUsername, String clientIp) {
        return isLocked(normalizedUsername, clientIp)
            ? LoginFailureDecision.LOCKED
            : LoginFailureDecision.RECORDED;
    }

    @Override
    public void clearFailure(String normalizedUsername, String clientIp) {
        redisGuardOperations.delete(List.of(
            RedisLoginAttemptKeys.failureKey(normalizedUsername, clientIp),
            RedisLoginAttemptKeys.lockKey(normalizedUsername, clientIp)
        ));
        redisGuardOperations.decrementIfPresent(RedisLoginAttemptKeys.accountFailureKey(normalizedUsername));
    }

    private boolean isLocked(String normalizedUsername, String clientIp) {
        return redisGuardOperations.hasKey(RedisLoginAttemptKeys.accountLockKey(normalizedUsername))
            || redisGuardOperations.hasKey(RedisLoginAttemptKeys.lockKey(normalizedUsername, clientIp));
    }

    private boolean exceeds(Long count, long limit) {
        return count != null && count > limit;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
