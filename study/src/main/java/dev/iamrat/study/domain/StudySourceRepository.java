package dev.iamrat.study.domain;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudySourceRepository extends JpaRepository<StudySource, Long> {

    /** 히스토리 목록용 네 열. 문서마다 최대 60만 자인 본문을 읽지 않는다. */
    interface Header {
        Long getId();
        String getTitle();
        StudySource.QuestionStatus getQuestionStatus();
        LocalDateTime getCreatedAt();
    }

    Optional<StudySource> findByIdAndOwnerAccountId(Long id, Long ownerAccountId);

    List<Header> findHeadersByOwnerAccountIdOrderByIdDesc(Long ownerAccountId);

    List<StudySource> findByQuestionStatus(StudySource.QuestionStatus questionStatus);

    long countByOwnerAccountIdAndCreatedAtGreaterThanEqual(Long ownerAccountId, LocalDateTime from);

    /** 남의 자료는 403이 아니라 404로 숨긴다. 있는지조차 알리지 않는다. */
    default StudySource getOwned(Long id, Long ownerAccountId) {
        return findByIdAndOwnerAccountId(id, ownerAccountId)
            .orElseThrow(() -> new CustomException(StudyErrorCode.SOURCE_NOT_FOUND));
    }
}
