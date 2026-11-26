package dev.iamrat.board.view.application;

import dev.iamrat.board.post.application.PostViewCountService;
import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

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
    public void addViews(List<Long> postIds) {
        postViewCountService.addViews(postIds.stream()
            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting())));
    }
}
