package dev.iamrat.board.view.application;

import dev.iamrat.board.post.application.PostViewCountService;
import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 조회수는 부가 정보라 Redis나 Kafka가 응답하지 않아도 게시글 조회를 막지 않는다(fail-open).
 * Redis는 한 사람이 24시간 안에 다시 본 것을 거르는 데만 쓰고, 처음 본 조회만 Kafka로 보낸다.
 * DB 반영은 소비자가 한다. 응답의 조회수는 DB 값이라 방금 본 조회가 아직 빠져 있을 수 있다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ViewCountService {

    private final ViewCountStore viewCountStore;
    private final PostViewedPublisher postViewedPublisher;
    private final PostViewCountService postViewCountService;
    private final ViewOffsetStore viewOffsetStore;

    public void incrementIfNew(Long postId, Long accountId) {
        if (postId == null) throw new CustomException(CommonErrorCode.INVALID_INPUT);
        if (accountId == null) throw new CustomException(CommonErrorCode.INVALID_INPUT);

        boolean firstView;
        try {
            firstView = viewCountStore.markViewedIfAbsent(postId, accountId);
        } catch (DataAccessException e) {
            log.warn("조회수 증가 건너뜀(Redis 장애): postId={}", postId);
            return;
        }
        if (firstView) {
            postViewedPublisher.publish(postId);
        }
    }

    // 한 번 가져온 조회 이벤트를 글별로 묶어 글마다 UPDATE 한 번으로 더한다.
    // 파티션마다 다음 오프셋 행을 잠그고, 그보다 앞선 이벤트는 이미 반영했으니 거른다. 조회수와 오프셋이 같은 트랜잭션에 커밋된다.
    // 파티션도 글도 번호 순으로 잠가, 묶음 두 개가 같은 행을 반대 순서로 기다리지 않게 한다.
    @Transactional
    public void addViews(List<PostViewed> events) {
        Map<Integer, List<PostViewed>> byPartition = events.stream()
            .collect(Collectors.groupingBy(PostViewed::partition, TreeMap::new, Collectors.toList()));
        Map<Long, Long> viewsByPostId = new TreeMap<>();
        byPartition.forEach((partition, inPartition) -> {
            long next = viewOffsetStore.lockNextOffset(partition);
            long last = next - 1;
            for (PostViewed event : inPartition) {
                if (event.offset() < next) continue;
                viewsByPostId.merge(event.postId(), 1L, Long::sum);
                last = Math.max(last, event.offset());
            }
            if (last >= next) viewOffsetStore.saveNextOffset(partition, last + 1);
        });
        postViewCountService.addViews(viewsByPostId);
    }
}
