package dev.iamrat.study.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudyQuestionRepository extends JpaRepository<StudyQuestion, Long> {

    List<StudyQuestion> findBySourceIdOrderById(Long sourceId);

    Optional<StudyQuestion> findByIdAndOwnerAccountId(Long id, Long ownerAccountId);

    /** 행: [문서 id(Long), 문제 수(Long), 못 맞힌 수(Long), 그중 틀린 적 있는 수(Long)] */
    @Query("select q.sourceId, count(q), "
        + "sum(case when q.solved = false then 1 else 0 end), "
        + "sum(case when q.solved = false and q.wrongCount > 0 then 1 else 0 end) "
        + "from StudyQuestion q where q.sourceId in :sourceIds group by q.sourceId")
    List<Object[]> countsBySource(@Param("sourceIds") Collection<Long> sourceIds);
}
