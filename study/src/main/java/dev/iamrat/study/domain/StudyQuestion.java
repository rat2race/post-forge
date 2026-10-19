package dev.iamrat.study.domain;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "study_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sourceId;

    @Column(nullable = false)
    private Long ownerAccountId;

    @Column(nullable = false, length = 500)
    private String question;

    @Column(nullable = false, length = 100)
    private String answer;

    @Column(nullable = false, length = 1000)
    private String evidence;

    // 맞히면 true. 못 맞힌 문제는 맞힐 때까지 복습하기에 남는다.
    @Column(nullable = false)
    private boolean solved;

    @Column(nullable = false)
    private int wrongCount;

    // 같은 문제를 동시에 두 번 제출하면 늦게 커밋하는 쪽이 실패한다.
    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** 근거가 자료에, 정답 용어가 근거에 그대로 있어야 만들어진다. */
    public static StudyQuestion create(StudySource source, String question, String answer, String evidence,
                                       LocalDateTime now) {
        if (!EvidenceVerifier.isQuoted(source.getContent(), evidence)
            || !EvidenceVerifier.normalize(evidence).contains(EvidenceVerifier.normalize(answer))) {
            throw new CustomException(StudyErrorCode.EVIDENCE_NOT_IN_SOURCE);
        }
        StudyQuestion created = new StudyQuestion();
        created.sourceId = source.getId();
        created.ownerAccountId = source.getOwnerAccountId();
        created.question = question;
        created.answer = answer;
        created.evidence = evidence;
        created.createdAt = now;
        return created;
    }

    /** 정답 용어와 비교해 채점한다. 맞히면 끝나고, 틀리면 틀린 횟수만 오른다. 이미 맞힌 문제는 다시 받지 않는다. */
    public boolean submit(String input) {
        if (solved) {
            throw new CustomException(StudyErrorCode.ALREADY_SOLVED);
        }
        boolean correct = AnswerMatcher.matches(input, answer);
        if (correct) {
            solved = true;
        } else {
            wrongCount++;
        }
        return correct;
    }
}
