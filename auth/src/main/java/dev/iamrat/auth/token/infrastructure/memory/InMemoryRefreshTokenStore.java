package dev.iamrat.auth.token.infrastructure.memory;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.auth.token.application.RefreshTokenStore;
import dev.iamrat.core.global.exception.CustomException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryRefreshTokenStore implements RefreshTokenStore {

    private final Map<Long, String> refreshTokens = new ConcurrentHashMap<>();

    @Override
    public void validate(Long accountId, String requestToken) {
        String storedToken = refreshTokens.get(accountId);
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
        refreshTokens.put(accountId, refreshToken);
    }

    @Override
    public void delete(Long accountId) {
        refreshTokens.remove(accountId);
    }
}
