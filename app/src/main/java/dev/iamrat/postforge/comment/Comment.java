package dev.iamrat.postforge.comment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

// 글·부모 댓글은 연관 관계 대신 id 칸으로만 둔다. 목록에서 지연 로딩이 일어날 곳이 없다.
@Entity
@Table(name = "comments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false, updatable = false)
    private Long postId;

    @Column(name = "parent_id", updatable = false)
    private Long parentId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private Long accountId;

    @Column(nullable = false, length = 20, updatable = false)
    private String nickname;

    @Column(nullable = false, length = 500)
    private String content;

    // Post와 같은 이유로 좋아요 수는 JPA가 쓰지 않는다.
    @Column(name = "like_count", insertable = false, updatable = false)
    private long likeCount;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "modified_at", nullable = false)
    private LocalDateTime modifiedAt;

    public Comment(Long postId, Long parentId, Long accountId, String nickname, String content) {
        this.postId = postId;
        this.parentId = parentId;
        this.accountId = accountId;
        this.nickname = nickname;
        this.content = content;
    }

    public void update(String content) {
        this.content = content;
    }

    public boolean isWrittenBy(Long accountId) {
        return this.accountId.equals(accountId);
    }

    public boolean isReply() {
        return parentId != null;
    }
}
