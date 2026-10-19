package dev.iamrat.postforge.post;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

    // 앞뒤에 %가 붙어 B-tree 인덱스를 쓰지 못하고 전체를 훑는다. 측정에서 병목인지 확인한다.
    @Query("""
        SELECT p FROM Post p
        WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
           OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))
        """)
    Page<Post> search(@Param("keyword") String keyword, Pageable pageable);

    // 목록 한 쪽의 댓글 수를 한 번에 센다. 행마다 [post_id, count]다.
    @Query(value = "SELECT post_id, count(*) FROM comments WHERE post_id IN (:postIds) GROUP BY post_id",
        nativeQuery = true)
    List<Object[]> countComments(@Param("postIds") List<Long> postIds);
}
