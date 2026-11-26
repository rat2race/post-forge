package dev.iamrat.board.post.application;

import dev.iamrat.board.post.domain.PostRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PostViewCountService {
    private final PostRepository postRepository;

    // 한 번에 받은 묶음을 한 트랜잭션으로 더한다. 중간에 실패하면 묶음 전체가 롤백되고 오프셋도 커밋되지 않는다.
    // 지워진 글은 0행 갱신으로 지나간다.
    @Transactional
    public void addViews(Map<Long, Long> viewsByPostId) {
        viewsByPostId.forEach(postRepository::addViews);
    }
}
