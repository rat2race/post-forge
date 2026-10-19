package dev.iamrat.postforge.comment;

import java.time.LocalDateTime;

public record CommentResponse(
    Long id,
    Long postId,
    Long parentId,
    Long accountId,
    String nickname,
    String content,
    long likeCount,
    boolean isLiked,
    LocalDateTime createdAt,
    LocalDateTime modifiedAt
) {

    public static CommentResponse of(Comment comment, boolean isLiked) {
        return new CommentResponse(
            comment.getId(),
            comment.getPostId(),
            comment.getParentId(),
            comment.getAccountId(),
            comment.getNickname(),
            comment.getContent(),
            comment.getLikeCount(),
            isLiked,
            comment.getCreatedAt(),
            comment.getModifiedAt()
        );
    }
}
