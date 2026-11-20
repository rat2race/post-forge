package dev.iamrat.board.post.application;

import dev.iamrat.board.post.domain.PostRepository;
import dev.iamrat.board.post.domain.Post;
import dev.iamrat.board.support.error.BoardErrorCode;
import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostViewCountService {
    private final PostRepository postRepository;

    public long getViewCount(Long postId) {
        if (postId == null) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }

        return postRepository.findById(postId)
            .map(Post::getViews)
            .orElseThrow(() -> new CustomException(BoardErrorCode.POST_NOT_FOUND));
    }

    public Map<Long, Long> findViewCounts(List<Long> postIds) {
        if (postIds == null) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }

        Map<Long, Long> result = new HashMap<>();
        postRepository.findAllById(postIds).forEach(post -> result.put(post.getId(), post.getViews()));

        return result;
    }

    /**
     * 조회수를 올리고 DB에 남은 값을 돌려준다. 받은 값이 DB보다 작으면 DB 값을 그대로 둔다.
     */
    @Transactional
    public long raiseViewCount(Long postId, long views) {
        if (postId == null) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }

        if (postRepository.raiseViews(postId, views) > 0) {
            return views;
        }
        return postRepository.findById(postId)
            .map(Post::getViews)
            .orElse(views);
    }
}
