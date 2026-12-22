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

    @Modifying
    @Query("UPDATE Post p SET p.views = :views WHERE p.id = :id AND p.views < :views")
    int raiseViews(@Param("id") Long id, @Param("views") long views);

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

    private static Sort withIdTieBreak(Sort sort) {
        Sort.Direction direction = sort.stream().findFirst().map(Sort.Order::getDirection).orElse(Sort.Direction.DESC);
        return sort.and(Sort.by(direction, "id"));
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
