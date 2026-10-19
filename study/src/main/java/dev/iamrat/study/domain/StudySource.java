package dev.iamrat.study.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "study_sources")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudySource {

    public enum QuestionStatus { GENERATING, READY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ownerAccountId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 20000)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionStatus questionStatus;

    // LLM이 낸 문제 초안 수. 0이면 LLM이 응답하지 않은 것이다.
    @Column(nullable = false)
    private int draftedQuestionCount;

    // 쓸 수 없어 버린 초안 수.
    @Column(nullable = false)
    private int discardedQuestionCount;

    // 원래 생성 작업과 기동 직후 복구가 같은 자료를 함께 맡아도 한쪽 저장만 남게 한다.
    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static StudySource create(Long ownerAccountId, String title, String content, LocalDateTime now) {
        StudySource source = new StudySource();
        source.ownerAccountId = ownerAccountId;
        source.title = title;
        source.content = content;
        source.questionStatus = QuestionStatus.GENERATING;
        source.createdAt = now;
        return source;
    }

    public void questionsReady(int draftedQuestionCount, int discardedQuestionCount) {
        this.questionStatus = QuestionStatus.READY;
        this.draftedQuestionCount = draftedQuestionCount;
        this.discardedQuestionCount = discardedQuestionCount;
    }
}
