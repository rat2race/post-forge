package dev.iamrat.board.view.infrastructure.redis;

import dev.iamrat.board.view.application.ViewCountStore;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

import static dev.iamrat.board.view.infrastructure.redis.ViewCountRedisKeys.viewGuardKey;

@Repository
@RequiredArgsConstructor
public class ViewCountRedisRepository implements ViewCountStore {

    private static final long VIEW_GUARD_TTL_HOURS = 24;

    private final RedisTemplate<String, String> redisTemplate;

    @Override
    public boolean markViewedIfAbsent(Long postId, Long accountId) {
        Boolean isNew = redisTemplate.opsForValue()
            .setIfAbsent(viewGuardKey(postId, accountId), "Viewed", Duration.ofHours(VIEW_GUARD_TTL_HOURS));
        return Boolean.TRUE.equals(isNew);
    }
}
