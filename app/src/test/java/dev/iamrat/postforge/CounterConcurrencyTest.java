package dev.iamrat.postforge;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.postforge.like.LikeResponse;
import dev.iamrat.postforge.like.LikeService;
import dev.iamrat.postforge.post.Post;
import dev.iamrat.postforge.post.PostRepository;
import dev.iamrat.postforge.post.PostService;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 조회수·좋아요 수를 동시 요청으로 확인한다. 요청마다 커밋해야 갱신 손실이 드러나므로 테스트 트랜잭션으로 감싸지 않는다.
 * ON CONFLICT와 원자적 UPDATE는 PostgreSQL 동작이라 실제 PostgreSQL(Testcontainers)에서 돌린다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CounterConcurrencyTest {

    private static final int THREADS = 20;

    @Autowired
    PostService postService;

    @Autowired
    LikeService likeService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PostRepository postRepository;

    @Autowired
    PlatformTransactionManager transactionManager;

    List<Long> accountIds;
    long postId;
    long commentId;

    @BeforeEach
    void setUp() {
        accountIds = createAccounts(THREADS);
        Long writer = accountIds.get(0);
        postId = jdbc.queryForObject("""
            INSERT INTO posts (account_id, nickname, title, content, created_at, modified_at)
            VALUES (?, 'writer', '동시성', '동시성 테스트 본문', LOCALTIMESTAMP, LOCALTIMESTAMP)
            RETURNING id
            """, Long.class, writer);
        commentId = jdbc.queryForObject("""
            INSERT INTO comments (post_id, account_id, nickname, content, created_at, modified_at)
            VALUES (?, ?, 'writer', '동시성 댓글', LOCALTIMESTAMP, LOCALTIMESTAMP)
            RETURNING id
            """, Long.class, postId, writer);
    }

    @Test
    void concurrentReadsCountEveryView() throws Exception {
        runConcurrently(50, i -> postService.read(postId, null));

        assertThat(column("posts", "views", postId)).isEqualTo(50);
    }

    @Test
    void concurrentLikesFromDifferentAccountsAreAllCounted() throws Exception {
        runConcurrently(THREADS, i -> likeService.likePost(postId, accountIds.get(i)));

        assertThat(column("posts", "like_count", postId)).isEqualTo(THREADS);
        assertThat(likeRows("post_like", "post_id", postId)).isEqualTo(THREADS);
    }

    @Test
    void sameAccountLikingTwiceAtOnceCountsOnce() throws Exception {
        Long accountId = accountIds.get(1);

        runConcurrently(2, i -> likeService.likePost(postId, accountId));

        assertThat(column("posts", "like_count", postId)).isEqualTo(1);
        assertThat(likeRows("post_like", "post_id", postId)).isEqualTo(1);
    }

    @Test
    void sameAccountUnlikingTwiceAtOnceRemovesOnce() throws Exception {
        Long accountId = accountIds.get(1);
        likeService.likePost(postId, accountId);

        runConcurrently(2, i -> likeService.unlikePost(postId, accountId));

        assertThat(column("posts", "like_count", postId)).isZero();
        assertThat(likeRows("post_like", "post_id", postId)).isZero();
    }

    @Test
    void concurrentCommentLikesAreAllCounted() throws Exception {
        runConcurrently(THREADS, i -> likeService.likeComment(postId, commentId, accountIds.get(i)));

        assertThat(column("comments", "like_count", commentId)).isEqualTo(THREADS);
        assertThat(likeRows("comment_like", "comment_id", commentId)).isEqualTo(THREADS);
    }

    // 글을 읽어 둔 사이 다른 트랜잭션이 조회수를 올려도, 글 수정이 읽어 둔 옛 값(0)으로 덮어쓰지 않는다.
    // views를 JPA 쓰기에서 빼지 않으면 Hibernate의 UPDATE가 views = 0을 함께 실어 이 테스트가 실패한다.
    @Test
    void editingPostKeepsViewsAddedMeanwhile() {
        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        TransactionTemplate other = new TransactionTemplate(transactionManager);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        outer.executeWithoutResult(status -> {
            Post post = postRepository.findById(postId).orElseThrow();
            other.executeWithoutResult(s -> jdbc.update("UPDATE posts SET views = views + 1 WHERE id = ?", postId));
            post.update("고친 제목", "고친 본문입니다. 열 글자 이상.");
        });

        assertThat(column("posts", "views", postId)).isEqualTo(1);
    }

    @Test
    void repeatedRequestsAreIdempotent() {
        Long accountId = accountIds.get(2);

        assertThat(likeService.likePost(postId, accountId)).isEqualTo(new LikeResponse(true, 1));
        assertThat(likeService.likePost(postId, accountId)).isEqualTo(new LikeResponse(true, 1));
        assertThat(likeService.unlikePost(postId, accountId)).isEqualTo(new LikeResponse(false, 0));
        assertThat(likeService.unlikePost(postId, accountId)).isEqualTo(new LikeResponse(false, 0));
    }

    /** 스레드를 모두 세워 둔 뒤 한꺼번에 출발시킨다. 하나라도 예외를 던지면 테스트가 실패한다. */
    private void runConcurrently(int count, IntConsumer task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Void>> futures = IntStream.range(0, count)
                .mapToObj(i -> pool.submit((Callable<Void>) () -> {
                    start.await();
                    task.accept(i);
                    return null;
                }))
                .toList();
            start.countDown();
            for (Future<Void> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private List<Long> createAccounts(int count) {
        String prefix = "c" + Long.toString(System.nanoTime(), 36);
        return jdbc.queryForList("""
            INSERT INTO accounts (username, password, nickname)
            SELECT ? || g, 'not-used', ? || g FROM generate_series(1, ?) AS g
            RETURNING id
            """, Long.class, prefix, prefix, count);
    }

    private long column(String table, String column, long id) {
        return jdbc.queryForObject("SELECT " + column + " FROM " + table + " WHERE id = ?", Long.class, id);
    }

    private long likeRows(String table, String targetColumn, long targetId) {
        return jdbc.queryForObject(
            "SELECT count(*) FROM " + table + " WHERE " + targetColumn + " = ?", Long.class, targetId);
    }
}
