package dev.iamrat.study.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyQuestionRepository extends JpaRepository<StudyQuestion, Long> {

    List<StudyQuestion> findBySourceIdOrderById(Long sourceId);

    Optional<StudyQuestion> findByIdAndOwnerAccountId(Long id, Long ownerAccountId);
}
