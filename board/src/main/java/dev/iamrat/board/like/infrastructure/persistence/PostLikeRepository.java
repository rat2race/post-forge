package dev.iamrat.board.like.infrastructure.persistence;

import dev.iamrat.board.like.domain.PostLike;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Repository
public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    boolean existsByPost_IdAndAccountId(Long postId, Long accountId);

    long countByPost_Id(Long postId);

    @Query("SELECT pl.post.id, COUNT(pl) FROM PostLike pl WHERE pl.post.id IN :postIds GROUP BY pl.post.id")
    List<Object[]> countByPostIds(@Param("postIds") List<Long> postIds);

    @Query("SELECT pl.post.id FROM PostLike pl WHERE pl.accountId = :accountId AND pl.post.id IN :postIds")
    Set<Long> findLikedPostIdsByAccountIdAndPostIds(@Param("accountId") Long accountId, @Param("postIds") List<Long> postIds);

    @Modifying
    @Query(value = """
        INSERT INTO post_like (post_id, account_id, created_at, modified_at, created_by, modified_by)
        VALUES (:postId, :accountId, :now, :now, :auditor, :auditor)
        ON CONFLICT (post_id, account_id) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
        @Param("postId") Long postId,
        @Param("accountId") Long accountId,
        @Param("now") LocalDateTime now,
        @Param("auditor") String auditor
    );

    @Modifying
    @Query("DELETE FROM PostLike l WHERE l.post.id = :postId AND l.accountId = :accountId")
    int deleteByPostIdAndAccountId(@Param("postId") Long postId, @Param("accountId") Long accountId);
}
