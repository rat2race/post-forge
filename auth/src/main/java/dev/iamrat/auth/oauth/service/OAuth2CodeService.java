package dev.iamrat.auth.oauth.service;

import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class OAuth2CodeService {
    private static final String CODE_PREFIX = "oauth2_code:";
    private static final long CODE_TTL_SECONDS = 60;

    private final RedisTemplate<String, String> redisTemplate;

    public String createCode(Long accountId) {
        if (accountId == null) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
        String code = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(
                CODE_PREFIX + code,
                String.valueOf(accountId),
                CODE_TTL_SECONDS,
                TimeUnit.SECONDS
        );
        return code;
    }

    public Long exchangeCode(String code) {
        String key = CODE_PREFIX + code;
        String accountId = redisTemplate.opsForValue().getAndDelete(key);
        if (accountId == null) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
        try {
            return Long.valueOf(accountId);
        } catch (NumberFormatException e) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
    }
}
