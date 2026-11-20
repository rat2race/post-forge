package dev.iamrat.board.post.domain;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    // 더 큰 값일 때만 쓴다. Redis가 옛 스냅샷으로 되살아나 작은 값을 들고 와도 DB 조회수는 줄지 않는다.
    @Modifying
    @Query("UPDATE Post p SET p.views = :views WHERE p.id = :id AND p.views < :views")
    int raiseViews(@Param("id") Long id, @Param("views") long views);

    // 읽은 값을 다시 쓰지 않고 한 문장으로 더한다. 동시 요청은 행 잠금 순서대로 서로의 결과 위에 더한다.
    @Modifying
    @Query("UPDATE Post p SET p.likeCount = p.likeCount + :delta WHERE p.id = :id")
    void addLikeCount(@Param("id") Long id, @Param("delta") long delta);

    @Modifying
    @Query("UPDATE Post p SET p.nickname = :nickname WHERE p.accountId = :accountId")
    void updateNickname(@Param("accountId") Long accountId, @Param("nickname") String nickname);

    @Query("SELECT p.id FROM Post p")
    Page<Long> findIds(Pageable pageable);

    @Query("SELECT p.id FROM Post p WHERE lower(p.title) LIKE :pattern ESCAPE '\\' OR lower(p.content) LIKE :pattern ESCAPE '\\'")
    Page<Long> findIdsByPattern(@Param("pattern") String pattern, Pageable pageable);

    // 제목이나 본문에 검색어가 들어간 글을 대소문자 구분 없이 찾는다. 검색어가 비면 전체다.
    // 그 쪽의 id만 먼저 고르고 본문은 id로 읽는다. 행 전체를 정렬 순서대로 읽으면 건너뛰는 쪽 수만큼 본문까지 읽게 된다.
    default Page<Post> findByKeyword(String keyword, Pageable pageable) {
        Pageable stable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), withIdTieBreak(pageable.getSort()));
        Page<Long> ids = keyword == null || keyword.isBlank()
            ? findIds(stable)
            : findIdsByPattern("%" + escapeLike(keyword.toLowerCase(Locale.ROOT)) + "%", stable);

        Map<Long, Post> posts = findAllById(ids.getContent()).stream()
            .collect(Collectors.toMap(Post::getId, Function.identity()));
        List<Post> ordered = ids.getContent().stream()
            .map(posts::get)
            .filter(Objects::nonNull)
            .toList();
        return new PageImpl<>(ordered, pageable, ids.getTotalElements());
    }

    // 정렬 값이 같은 글의 순서를 id로 고정한다. 쪽을 넘길 때 같은 글이 두 번 나오거나 빠지지 않는다.
    private static Sort withIdTieBreak(Sort sort) {
        Sort.Direction direction = sort.stream().findFirst().map(Sort.Order::getDirection).orElse(Sort.Direction.DESC);
        return sort.and(Sort.by(direction, "id"));
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
