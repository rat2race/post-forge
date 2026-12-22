package dev.iamrat.support.redis;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisGuardOperations {
    private static final String MARKER_VALUE = "1";
    private static final DefaultRedisScript<Long> INCREMENT_WITH_EXPIRY = new DefaultRedisScript<>(
        "local count = redis.call('INCR', KEYS[1]) "
            + "if redis.call('TTL', KEYS[1]) < 0 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end "
            + "return count",
        Long.class);
    private static final DefaultRedisScript<Long> DECREMENT_IF_PRESENT = new DefaultRedisScript<>(
        "if redis.call('EXISTS', KEYS[1]) == 1 then return redis.call('DECR', KEYS[1]) end return 0",
        Long.class);

    private final RedisTemplate<String, String> redisTemplate;

    public Long incrementWithExpiry(String key, long windowSeconds) {
        return redisTemplate.execute(INCREMENT_WITH_EXPIRY, List.of(key), Long.toString(windowSeconds));
    }

    public void decrementIfPresent(String key) {
        redisTemplate.execute(DECREMENT_IF_PRESENT, List.of(key));
    }

    public boolean markIfAbsent(String key, long ttlSeconds) {
        Boolean marked = redisTemplate.opsForValue()
            .setIfAbsent(key, MARKER_VALUE, Duration.ofSeconds(ttlSeconds));
        return Boolean.TRUE.equals(marked);
    }

    public void mark(String key, long ttlSeconds) {
        redisTemplate.opsForValue().set(key, MARKER_VALUE, Duration.ofSeconds(ttlSeconds));
    }

    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    public void delete(Collection<String> keys) {
        redisTemplate.delete(keys);
    }
}
