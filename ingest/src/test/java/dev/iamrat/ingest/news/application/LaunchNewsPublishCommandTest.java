package dev.iamrat.ingest.news.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.core.board.post.PostPublishOrigin;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LaunchNewsPublishCommandTest {

    @Test
    @DisplayName("category가 null이면 GENERAL로 정규화한다")
    void normalizesNullCategoryToGeneral() {
        LaunchNewsPublishCommand command = new LaunchNewsPublishCommand(
            "갤럭시북",
            5,
            3,
            List.of("출시"),
            null,
            PostPublishOrigin.SYSTEM_BATCH
        );

        assertThat(command.category()).isEqualTo(BoardCategory.GENERAL);
    }
}
