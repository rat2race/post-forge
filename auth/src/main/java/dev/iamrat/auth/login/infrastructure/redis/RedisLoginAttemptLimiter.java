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
        if (redisGuardOperations.hasKey(RedisLoginAttemptKeys.lockKey(evaluation.normalizedUsername()))) {
            return LoginAttemptDecision.LOCKED;
        }

        Long userRate = redisGuardOperations.incrementWithExpiry(
            RedisLoginAttemptKeys.usernameRateKey(evaluation.normalizedUsername()),
            evaluation.windowSeconds()
        );

        if (exceeds(userRate, evaluation.userLimit())) {
            return LoginAttemptDecision.USER_RATE_LIMITED;
        }

        if (!isBlank(evaluation.clientIp())) {
            Long ipRate = redisGuardOperations.incrementWithExpiry(
                RedisLoginAttemptKeys.ipRateKey(evaluation.clientIp()),
                evaluation.windowSeconds()
            );
            if (exceeds(ipRate, evaluation.ipLimit())) {
                return LoginAttemptDecision.IP_RATE_LIMITED;
            }
        }

        return countAttempt(evaluation);
    }

    // 비밀번호를 대조하기 전에 시도를 센다. 대조한 뒤에 세면 동시에 들어온 요청이 모두 잠금 확인을 통과해 한도보다 많이 대조한다.
    // 성공하면 clearFailure가 이 수와 잠금을 지우므로 남는 것은 실패한 시도뿐이다.
    private LoginAttemptDecision countAttempt(LoginAttemptEvaluation evaluation) {
        Long attempts = redisGuardOperations.incrementWithExpiry(
            RedisLoginAttemptKeys.failureKey(evaluation.normalizedUsername()),
            evaluation.failureWindowSeconds()
        );
        if (attempts == null || attempts < evaluation.failureLimit()) {
            return LoginAttemptDecision.ALLOWED;
        }

        redisGuardOperations.mark(RedisLoginAttemptKeys.lockKey(evaluation.normalizedUsername()), evaluation.lockSeconds());
        return attempts == evaluation.failureLimit() ? LoginAttemptDecision.ALLOWED : LoginAttemptDecision.LOCKED;
    }

    @Override
    public LoginFailureDecision recordFailure(String normalizedUsername) {
        return redisGuardOperations.hasKey(RedisLoginAttemptKeys.lockKey(normalizedUsername))
            ? LoginFailureDecision.LOCKED
            : LoginFailureDecision.RECORDED;
    }

    @Override
    public void clearFailure(String normalizedUsername) {
        redisGuardOperations.delete(List.of(
            RedisLoginAttemptKeys.failureKey(normalizedUsername),
            RedisLoginAttemptKeys.lockKey(normalizedUsername)
        ));
    }

    private boolean exceeds(Long count, long limit) {
        return count != null && count > limit;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
