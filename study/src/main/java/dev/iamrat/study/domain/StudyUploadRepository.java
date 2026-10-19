package dev.iamrat.study.domain;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyUploadRepository extends JpaRepository<StudyUpload, Long> {

    long countByOwnerAccountIdAndCreatedAtGreaterThanEqual(Long ownerAccountId, LocalDateTime from);
}
