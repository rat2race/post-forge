package dev.iamrat.support.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AuditorAwareConfigTest {

    @Test
    @DisplayName("auditing 시간은 주입된 Clock을 사용한다")
    void auditingDateTimeProvider_usesInjectedClock() {
        Clock clock = Clock.fixed(
            Instant.parse("2026-06-21T00:00:00Z"),
            ZoneId.of("Asia/Seoul")
        );

        assertThat(new AuditorAwareConfig().auditingDateTimeProvider(clock).getNow())
            .contains(LocalDateTime.of(2026, 6, 21, 9, 0));
    }
}
