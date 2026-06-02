package dev.iamrat.board.view.application;

import dev.iamrat.board.post.application.PostViewCountService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ViewCountServiceTest {

    @Mock
    private PostViewCountService postViewCountService;

    @InjectMocks
    private ViewCountService viewCountService;

    @Test
    @DisplayName("조회수는 DB 값을 그대로 반환한다")
    void getViewCount_returnsDbValue() {
        given(postViewCountService.getViewCount(1L)).willReturn(12L);

        long viewCount = viewCountService.getViewCount(1L);

        assertThat(viewCount).isEqualTo(12L);
        verify(postViewCountService).getViewCount(1L);
    }

    @Test
    @DisplayName("조회수 증가는 DB 증가 연산으로 위임한다")
    void incrementIfNew_delegatesDbIncrement() {
        viewCountService.incrementIfNew(1L, 10L);

        verify(postViewCountService).incrementViewCount(1L);
    }

    @Test
    @DisplayName("게시글 목록 조회수는 DB 일괄 조회 결과를 반환한다")
    void getViewCounts_returnsDbValues() {
        given(postViewCountService.findViewCounts(List.of(1L, 2L)))
            .willReturn(Map.of(1L, 12L, 2L, 7L));

        assertThat(viewCountService.getViewCounts(List.of(1L, 2L)))
            .isEqualTo(Map.of(1L, 12L, 2L, 7L));
    }
}
