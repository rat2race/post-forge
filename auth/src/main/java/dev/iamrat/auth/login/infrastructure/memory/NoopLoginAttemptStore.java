package dev.iamrat.auth.login.infrastructure.memory;

import dev.iamrat.auth.login.application.LoginAttemptStore;
import org.springframework.stereotype.Repository;

@Repository
public class NoopLoginAttemptStore implements LoginAttemptStore {

    @Override
    public boolean hasLock(String normalizedUsername) {
        return false;
    }

    @Override
    public Long incrementUserRate(String normalizedUsername, long windowSeconds) {
        return 1L;
    }

    @Override
    public Long incrementIpRate(String clientIp, long windowSeconds) {
        return 1L;
    }

    @Override
    public Long incrementFailure(String normalizedUsername, long windowSeconds) {
        return 1L;
    }

    @Override
    public void lock(String normalizedUsername, long lockSeconds) {
    }

    @Override
    public void clearFailureAndLock(String normalizedUsername) {
    }
}
