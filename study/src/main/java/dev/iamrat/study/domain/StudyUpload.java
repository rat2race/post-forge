package dev.iamrat.study.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 하루 업로드 상한을 세는 기록. 문서를 지워도 남으며, 계정 id와 올린 시각만 둔다. */
@Entity
@Table(name = "study_uploads")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyUpload {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ownerAccountId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static StudyUpload create(Long ownerAccountId, LocalDateTime now) {
        StudyUpload upload = new StudyUpload();
        upload.ownerAccountId = ownerAccountId;
        upload.createdAt = now;
        return upload;
    }
}
