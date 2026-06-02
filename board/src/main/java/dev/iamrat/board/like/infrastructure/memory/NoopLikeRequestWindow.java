package dev.iamrat.board.like.infrastructure.memory;

import dev.iamrat.board.like.application.LikeRequestWindow;
import org.springframework.stereotype.Repository;

@Repository
public class NoopLikeRequestWindow implements LikeRequestWindow {

    @Override
    public boolean markCooldownIfAbsent(String targetType, Long entityId, Long accountId, String action) {
        return true;
    }

    @Override
    public Long incrementRateCount(Long accountId) {
        return 1L;
    }

    @Override
    public void startRateWindow(Long accountId) {
    }
}
