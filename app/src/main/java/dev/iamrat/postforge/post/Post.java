package dev.iamrat.postforge.post;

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

@Entity
@Table(name = "posts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private Long accountId;

    @Column(nullable = false, length = 20, updatable = false)
    private String nickname;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 10000)
    private String content;

    // 조회수와 좋아요 수는 UPDATE ... SET x = x + 1 문장으로만 바꾼다. JPA가 이 칸을 쓰면
    // 글을 고칠 때 읽어 둔 옛 값으로 덮어써, 그사이 다른 요청이 올린 수를 잃는다.
    @Column(insertable = false, updatable = false)
    private long views;

    @Column(name = "like_count", insertable = false, updatable = false)
    private long likeCount;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "modified_at", nullable = false)
    private LocalDateTime modifiedAt;

    public Post(Long accountId, String nickname, String title, String content) {
        this.accountId = accountId;
        this.nickname = nickname;
        this.title = title;
        this.content = content;
    }

    public void update(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public boolean isWrittenBy(Long accountId) {
        return this.accountId.equals(accountId);
    }
}
