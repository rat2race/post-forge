package dev.iamrat.study.domain;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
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

    /** 파일 300쪽 분량. 붙여넣기와 파일 모두 이 상한을 따른다. */
    public static final int MAX_CONTENT_LENGTH = 600_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ownerAccountId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    // 파일에서 글자를 뽑으며 놓친 것(표·그림·스캔 쪽). 한 줄에 하나. 붙여넣기는 null이다.
    @Column(length = 1000)
    private String extractionNotes;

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

    public static StudySource create(Long ownerAccountId, String title, String content, String extractionNotes,
                                     LocalDateTime now) {
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new CustomException(StudyErrorCode.TEXT_TOO_LONG);
        }
        StudySource source = new StudySource();
        source.ownerAccountId = ownerAccountId;
        source.title = title;
        source.content = content;
        source.extractionNotes = extractionNotes;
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
