package dev.iamrat.postforge.post;

import java.time.LocalDateTime;

/** 목록 항목. 본문은 싣지 않는다. */
public record PostSummary(
    Long id,
    String title,
    String nickname,
    long views,
    long likeCount,
    long commentCount,
    LocalDateTime createdAt
) {

    public static PostSummary of(Post post, long commentCount) {
        return new PostSummary(
            post.getId(),
            post.getTitle(),
            post.getNickname(),
            post.getViews(),
            post.getLikeCount(),
            commentCount,
            post.getCreatedAt()
        );
    }
}
