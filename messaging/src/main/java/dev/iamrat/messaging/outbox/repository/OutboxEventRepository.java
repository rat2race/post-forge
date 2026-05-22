package dev.iamrat.messaging.outbox.repository;

import dev.iamrat.messaging.outbox.entity.OutboxEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    Optional<OutboxEvent> findByEventId(String eventId);

    @Query(value = """
        select *
          from outbox_events
         where status in ('PENDING', 'FAILED')
           and available_at <= current_timestamp
           and retry_count < :maxRetries
         order by available_at asc, id asc
         limit :limit
         for update skip locked
        """, nativeQuery = true)
    List<OutboxEvent> findClaimableForUpdate(@Param("limit") int limit, @Param("maxRetries") int maxRetries);
}
