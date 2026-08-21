package dev.iamrat.ingest.news.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.core.board.post.PostPublishOrigin;
import dev.iamrat.ingest.news.domain.TrackedKeyword;
import dev.iamrat.ingest.news.infrastructure.persistence.TrackedKeywordRepository;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LaunchNewsPublishSchedulerTest {

    @Mock
    private TrackedKeywordRepository trackedKeywordRepository;

    @Mock
    private PublishLaunchNewsUseCase publishLaunchNewsUseCase;

    @InjectMocks
    private LaunchNewsPublishScheduler scheduler;

    @Test
    @DisplayName("활성 추적 키워드를 시스템 배치 출시 뉴스로 게시한다")
    void publishesActiveTrackedKeywordsAsSystemBatchLaunchNews() {
        given(trackedKeywordRepository.findByEnabledTrue()).willReturn(List.of(
            TrackedKeyword.builder()
                .keyword("갤럭시북")
                .displayCount(7)
                .enabled(true)
                .category(BoardCategory.DIGITAL)
                .build()
        ));

        scheduler.publishTrackedLaunchNews();

        ArgumentCaptor<LaunchNewsPublishCommand> captor = ArgumentCaptor.forClass(LaunchNewsPublishCommand.class);
        verify(publishLaunchNewsUseCase).publish(captor.capture());
        assertThat(captor.getValue().keyword()).isEqualTo("갤럭시북");
        assertThat(captor.getValue().displayCount()).isEqualTo(7);
        assertThat(captor.getValue().category()).isEqualTo(BoardCategory.DIGITAL);
        assertThat(captor.getValue().publishOrigin()).isEqualTo(PostPublishOrigin.SYSTEM_BATCH);
    }
}
