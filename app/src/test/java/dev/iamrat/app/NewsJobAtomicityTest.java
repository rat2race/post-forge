package dev.iamrat.app;

import static org.assertj.core.api.Assertions.*;

import dev.iamrat.board.post.infrastructure.persistence.PostRepository;
import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.core.board.post.PostCategory;
import dev.iamrat.core.board.post.PostPublishOrigin;
import dev.iamrat.core.board.post.PostWriteCommand;
import dev.iamrat.ingest.news.application.DailyDigestPostRecorder;
import dev.iamrat.ingest.news.application.NewsJobService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "spring.config.import=optional:classpath:application-monitoring.yml")
@ActiveProfiles("test")
class NewsJobAtomicityTest {
    @Autowired NewsJobService jobs;
    @Autowired DailyDigestPostRecorder recorder;
    @Autowired PostRepository posts;

    @Test
    void publicationAndProgressCommitTogetherAndRollbackTogether() {
        var job = jobs.submitDigest(LocalDate.of(2026, 9, 21), 42L, null);
        jobs.claimNext();
        long before = posts.count();
        assertThatThrownBy(() -> recorder.record(command("rollback"), id -> {
            jobs.recordPost(job.jobId(), id);
            throw new IllegalStateException("checkpoint failed");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(posts.count()).isEqualTo(before);
        assertThat(jobs.find(job.jobId()).createdPostIds()).isEmpty();

        Long postId = recorder.record(command("commit"), id -> jobs.recordPost(job.jobId(), id));
        assertThat(posts.existsById(postId)).isTrue();
        assertThat(jobs.find(job.jobId()).createdPostIds()).containsExactly(postId);
    }

    private PostWriteCommand command(String title) {
        return new PostWriteCommand(title, "content", "summary", List.of(), 0L, "bot",
            PostCategory.DAILY_DIGEST, BoardCategory.DIGITAL, PostPublishOrigin.SYSTEM_BATCH);
    }
}
