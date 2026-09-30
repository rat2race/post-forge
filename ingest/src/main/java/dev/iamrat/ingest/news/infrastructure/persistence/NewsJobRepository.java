package dev.iamrat.ingest.news.infrastructure.persistence;

import dev.iamrat.ingest.news.domain.NewsPublishJob;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NewsJobRepository extends JpaRepository<NewsPublishJob, UUID> {
    Optional<NewsPublishJob> findByRequestKey(String requestKey);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select j from NewsPublishJob j
        where j.status = dev.iamrat.ingest.news.domain.NewsPublishJob.Status.QUEUED
           or (j.status in (dev.iamrat.ingest.news.domain.NewsPublishJob.Status.FAILED,
                            dev.iamrat.ingest.news.domain.NewsPublishJob.Status.INTERRUPTED)
               and j.nextAttemptAt <= :now)
        order by coalesce(j.nextAttemptAt, j.createdAt), j.createdAt, j.id
        """)
    List<NewsPublishJob> findReady(@Param("now") Instant now, Pageable pageable);
    List<NewsPublishJob> findByStatus(NewsPublishJob.Status status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from NewsPublishJob j where j.id = :id")
    Optional<NewsPublishJob> findLockedById(@Param("id") UUID id);
}
