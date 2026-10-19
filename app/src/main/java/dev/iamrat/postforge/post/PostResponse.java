package dev.iamrat.postforge.post;

import java.time.LocalDateTime;

public record PostResponse(
    Long id,
    Long accountId,
    String nickname,
    String title,
    String content,
    long views,
    long likeCount,
    boolean isLiked,
    LocalDateTime createdAt,
    LocalDateTime modifiedAt
) {

    public static PostResponse of(Post post, boolean isLiked) {
        return new PostResponse(
            post.getId(),
            post.getAccountId(),
            post.getNickname(),
            post.getTitle(),
            post.getContent(),
            post.getViews(),
            post.getLikeCount(),
            isLiked,
            post.getCreatedAt(),
            post.getModifiedAt()
        );
    }
}
