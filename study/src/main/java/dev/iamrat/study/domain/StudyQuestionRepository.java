package dev.iamrat.study.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyQuestionRepository extends JpaRepository<StudyQuestion, Long> {

    List<StudyQuestion> findBySourceIdOrderById(Long sourceId);
}
