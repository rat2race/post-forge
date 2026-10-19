package dev.iamrat.postforge.like;

import dev.iamrat.postforge.common.BusinessException;
import dev.iamrat.postforge.common.ErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 좋아요는 행 INSERT·DELETE와 카운터 UPDATE뿐이라 엔티티 없이 SQL로 다룬다.
 * 응답의 좋아요 수는 like_count 칸에서 읽고, 좋아요 행을 다시 세지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LikeService {

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional
    public LikeResponse likePost(Long postId, Long accountId) {
        requirePost(postId);
        addPostLike(postId, accountId);
        return new LikeResponse(true, postLikeCount(postId));
    }

    @Transactional
    public LikeResponse unlikePost(Long postId, Long accountId) {
        requirePost(postId);
        removePostLike(postId, accountId);
        return new LikeResponse(false, postLikeCount(postId));
    }

    @Transactional
    public LikeResponse likeComment(Long postId, Long commentId, Long accountId) {
        requireComment(postId, commentId);
        addCommentLike(commentId, accountId);
        return new LikeResponse(true, commentLikeCount(commentId));
    }

    @Transactional
    public LikeResponse unlikeComment(Long postId, Long commentId, Long accountId) {
        requireComment(postId, commentId);
        removeCommentLike(commentId, accountId);
        return new LikeResponse(false, commentLikeCount(commentId));
    }

    public boolean isPostLiked(Long postId, Long accountId) {
        if (accountId == null) {
            return false;
        }
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM post_like WHERE post_id = :postId AND account_id = :accountId)",
            Map.of("postId", postId, "accountId", accountId), Boolean.class));
    }

    public Set<Long> likedCommentIds(List<Long> commentIds, Long accountId) {
        if (accountId == null || commentIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.queryForList(
            "SELECT comment_id FROM comment_like WHERE account_id = :accountId AND comment_id IN (:commentIds)",
            Map.of("accountId", accountId, "commentIds", commentIds), Long.class));
    }

    // TODO(사용자): post_like에 (postId, accountId) 한 행을 넣고, 실제로 들어갔을 때만 posts.like_count를 1 올린다.
    // 이미 누른 상태면 아무것도 바꾸지 않는다. 같은 계정의 요청 두 개가 동시에 와도 수는 1만 올라야 한다.
    private void addPostLike(Long postId, Long accountId) {
        throw new UnsupportedOperationException("사용자 작성");
    }

    // TODO(사용자): post_like에서 (postId, accountId) 행을 지우고, 실제로 지웠을 때만 posts.like_count를 1 내린다.
    private void removePostLike(Long postId, Long accountId) {
        throw new UnsupportedOperationException("사용자 작성");
    }

    // TODO(사용자): addPostLike와 같은 규칙으로 comment_like와 comments.like_count를 다룬다.
    private void addCommentLike(Long commentId, Long accountId) {
        throw new UnsupportedOperationException("사용자 작성");
    }

    // TODO(사용자): removePostLike와 같은 규칙으로 comment_like와 comments.like_count를 다룬다.
    private void removeCommentLike(Long commentId, Long accountId) {
        throw new UnsupportedOperationException("사용자 작성");
    }

    // 없는 글에 INSERT하면 FK 위반(409)이 된다. 먼저 확인해 404로 답한다.
    private void requirePost(Long postId) {
        Boolean exists = jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM posts WHERE id = :postId)", Map.of("postId", postId), Boolean.class);
        if (!Boolean.TRUE.equals(exists)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
    }

    private void requireComment(Long postId, Long commentId) {
        Boolean exists = jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM comments WHERE id = :commentId AND post_id = :postId)",
            Map.of("commentId", commentId, "postId", postId), Boolean.class);
        if (!Boolean.TRUE.equals(exists)) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
    }

    private long postLikeCount(Long postId) {
        return jdbc.queryForObject(
            "SELECT like_count FROM posts WHERE id = :postId", Map.of("postId", postId), Long.class);
    }

    private long commentLikeCount(Long commentId) {
        return jdbc.queryForObject(
            "SELECT like_count FROM comments WHERE id = :commentId", Map.of("commentId", commentId), Long.class);
    }
}
