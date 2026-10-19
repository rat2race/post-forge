# 학습 플랫폼 단순 흐름 2단계: 올리기와 글자 뽑기 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** PDF·HWP·HWPX·TXT·MD 파일과 텍스트를 올리면 글자를 결정적으로 뽑아 문서로 저장한다. 상한을 넘거나 못 읽는 파일은 이유와 함께 거절한다. 하루 업로드는 계정당 20개다.

**Architecture:**
- 문서 본문을 `text`로 바꾸고 변환하며 놓친 것을 남긴다(V0003).
- TXT·MD는 이 JVM에서 읽는다.
- PDF·HWP·HWPX는 별도 JVM 프로세스(`ExtractMain`)에서 읽는다.
  - 프로세스 조건: 힙 256MB, 30초 제한, 외부 DTD·엔티티 차단.
  - 라이브러리가 메모리를 넘기거나 멈춰도 그 프로세스만 끝난다.
  - 서버 전체에서 변환은 한 번에 하나다(세마포어).
- 업로드 순서: 하루 상한 확인 → 파일 읽기 → 기존 생성 흐름.

**Tech Stack:** Java 21, Spring Boot 3.5.14, PDFBox 3.0.8, hwplib 1.1.11, hwpxlib 1.0.9(모두 Apache-2.0), Flyway, PostgreSQL 18(Testcontainers), JUnit 5, AssertJ

**Spec:** `docs/superpowers/specs/2026-10-19-study-simple-flow-design.md`

**선행:** 1단계(`2026-10-19-study-1-removal.md`)가 끝나 있어야 한다.

## Global Constraints

- 작업 브랜치는 `release/postforge-study`다. push하지 않는다.
- 커밋 메시지 형식:
  - 첫 줄은 한국어로 `type(scope): 요약`이다.
  - 빈 줄 하나를 두고 `- ` 목록을 쓴다. 한 줄에 변경점 하나다.
  - `Co-Authored-By` 줄은 넣지 않는다.
- 동작을 바꾸면 그 동작을 설명하는 문서를 같은 커밋에서 고친다.
- V0000은 고치지 않는다. 마이그레이션 헤더는 Owner·Purpose·Tables·Compatibility·Rollback·Verification이고, 표 이름에 `public.`을 붙인다.
- `ddl-auto=validate`이고, 테스트는 Docker(Testcontainers)가 필요하다.
- 상한은 신뢰 경계라 줄이지 않는다. spec 값을 그대로 쓴다.
  - 파일 20MB, PDF 300쪽, 글자 60만 자
  - 변환 30초, 동시 변환 1개(10초 기다려도 못 잡으면 503)
  - 하루 업로드 20개
- 변환 프로세스의 메모리는 힙 256MB로 묶는다(압축 해제 상한). spec에 처음 적었던 "압축 해제 100MB(형식별 사전 검사)"를 이것으로 바꿨다(spec 반영 완료).
  - 이유: 조사해 보니 PDFBox의 메모리 설정은 디코딩에 걸리지 않는다. hwplib에는 깨진 레코드에서 끝나지 않을 수 있는 경로가 있다. 같은 JVM 안에서는 둘 다 막을 수 없다.
- 원본 파일은 저장하지 않는다. 변환용 임시 파일은 끝나면 지운다.
- 업로드 고지 문구(spec): "개인 학습용이에요. 올린 문서와 문제는 나만 볼 수 있고, 다른 사람에게 공유되지 않아요." 화면은 4단계 Task 12에서 붙인다.

## File Structure

- 만듦 (`study/src/main/java/dev/iamrat/study/infrastructure/extract/`):
  - `ExtractedText.java`: 뽑은 글자와 놓친 것
  - `FileFormat.java`: 파일 앞 바이트로 형식 판별
  - `PlainText.java`: TXT·MD 읽기(UTF-8 → MS949)
  - `PdfText.java`, `HwpText.java`, `HwpxText.java`: 형식별 추출. 변환 프로세스 안에서만 쓴다.
  - `ObjectNotes.java`: 표·그림 수를 알림 문장으로
  - `ExtractMain.java`: 변환 프로세스 진입점
  - `UploadedFileReader.java`: 형식을 판별하고, 텍스트는 바로 읽고, 나머지는 변환 프로세스를 띄운다
- 만듦 (`study/src/test/java/dev/iamrat/study/infrastructure/extract/`):
  - 테스트: `FileFormatTest`, `PlainTextTest`, `PdfTextTest`, `HwpTextTest`, `HwpxTextTest`, `ObjectNotesTest`, `UploadedFileReaderTest`
  - 픽스처: `PdfFixtures`, `HwpFixtures`, `HwpxFixtures`
  - 테스트용 자식 진입점: `SleepingMain`, `GreedyMain`
- 만듦: `app/src/main/resources/db/migration/V0003__study_text_content_and_notes.sql`, `app/src/test/java/dev/iamrat/app/StudyUploadEndpointTest.java`
- 고침:
  - study: `build.gradle`, `StudySource`, `StudySourceRepository`, `StudySourceService`, `StudyController`, `StudyErrorCode`, `StudyFlowTest`
  - core·support: `core/.../CommonErrorCode.java`, `support/.../ExceptionResponseHandler.java`(+테스트)
  - app: `app/src/main/resources/application.yml`, `app/src/main/resources/static/index.html`(글자 수 상한·놓친 것 표시)
- 문서: `README.md`, `docs/api/README.md`, `docs/architecture/flows.md`, `docs/architecture/module-dependencies.md`, `docs/policy.md`, `docs/database/schema-ownership.md`, spec

---

### Task 3: 문서 크기·놓친 것·하루 업로드 상한 (V0003)

**Files:**
- 만듦: `V0003__study_text_content_and_notes.sql`
- 고침: `StudySource`, `StudySourceRepository`, `StudySourceService`, `StudyController`, `StudyErrorCode`, `StudyFlowTest`, `index.html`
- 문서: `docs/api/README.md`, `docs/policy.md`, `docs/database/schema-ownership.md`

**Interfaces:**
- Consumes: 1단계의 `StudySource.create`, `StudySourceService.create`
- Produces:
  - `StudySource.MAX_CONTENT_LENGTH = 600_000`
  - `StudySource.create(Long ownerAccountId, String title, String content, String extractionNotes, LocalDateTime now)`
  - `StudySource.getExtractionNotes()`
  - `StudySourceService` 쪽:
    - `create(Long, String, String)`(public, 붙여넣기)
    - `create(Long, String, String, List<String> notes)`(package-private)
    - `ensureUploadAllowed(Long)`(package-private)
    - `notesOf(StudySource) -> List<String>`(private static)
  - `SourceDetail(Long id, String title, String content, String questionStatus, int draftedQuestionCount, int discardedQuestionCount, List<String> extractionNotes, List<QuestionView> questions, String emptyReason, LocalDateTime createdAt)`
  - `StudyErrorCode.TEXT_TOO_LONG`(422), `StudyErrorCode.DAILY_UPLOAD_LIMIT`(429)

- [ ] **Step 1: 테스트를 쓴다**

`StudyFlowTest`에 세 테스트를 더한다. `resumesStuckGenerationWhenApplicationIsReady`의 `StudySource.create(me, "끊긴 자료", CONTENT, NOW)`는 `StudySource.create(me, "끊긴 자료", CONTENT, null, NOW)`로 바꾼다.

```java
    @Test
    @DisplayName("계정마다 하루 20개까지 올릴 수 있고, 다음 날 다시 올릴 수 있다")
    void dailyUploadLimitResetsNextDay() {
        for (int i = 0; i < 20; i++) {
            sources.create(me, "자료 " + i, CONTENT);
        }

        assertThatThrownBy(() -> sources.create(me, "21번째", CONTENT))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.DAILY_UPLOAD_LIMIT);

        clock.advance(Duration.ofDays(1));
        assertThat(sources.create(me, "다음 날", CONTENT)).isNotNull();
    }

    @Test
    @DisplayName("60만 자를 넘는 자료는 받지 않는다")
    void rejectsTooLongContent() {
        assertThatThrownBy(() -> sources.create(me, "긴 자료", "가".repeat(600_001)))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TEXT_TOO_LONG);
    }

    @Test
    @DisplayName("변환하며 놓친 것은 줄마다 나뉘어 상세에 나온다")
    void extractionNotesAppearInDetail() {
        Long sourceId = sources.create(me, "변환 자료", CONTENT, List.of("그림 2개는 빠졌어요", "표 1개는 줄글로 풀렸어요"));

        assertThat(sources.get(me, sourceId).extractionNotes())
            .containsExactly("그림 2개는 빠졌어요", "표 1개는 줄글로 풀렸어요");
    }
```

Run: `./gradlew :study:compileTestJava`
Expected: FAIL(`StudySource.create` 인자 수, `extractionNotes()`, `DAILY_UPLOAD_LIMIT`가 없다)

- [ ] **Step 2: 마이그레이션을 쓴다**

`app/src/main/resources/db/migration/V0003__study_text_content_and_notes.sql`:

```sql
-- Owner: study
-- Purpose: 파일 300쪽 분량까지 담도록 자료 본문을 text로 바꾸고, 변환하며 놓친 것을 남길 열을 더한다(ADR-009).
-- Tables: study_sources(content를 text로, extraction_notes 추가)
-- Compatibility: varchar에서 text로 바꿔도 데이터는 그대로다.
-- Rollback: extraction_notes를 지우고 content를 character varying(20000)으로 되돌린다. 2만 자를 넘는 행이 있으면 되돌릴 수 없다.
-- Verification: 빈 DB에 V0000~V0003을 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

ALTER TABLE public.study_sources
    ALTER COLUMN content TYPE text,
    ADD COLUMN extraction_notes character varying(1000);
```

- [ ] **Step 3: 엔티티·저장소·오류 코드를 바꾼다**

`StudyErrorCode`의 enum 값 끝에 둘을 더한다(앞 값 끝의 `;`를 `,`로 바꾼다).

```java
    TEXT_TOO_LONG(HttpStatus.UNPROCESSABLE_ENTITY, "글자가 너무 많아요. 60만 자(300쪽 분량)까지 올릴 수 있어요"),
    DAILY_UPLOAD_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "오늘은 문서를 20개까지 올릴 수 있어요. 내일 다시 올려 주세요");
```

`StudySource`
- 클래스 맨 위(enum 아래)에 상수를 둔다.

```java
    /** 파일 300쪽 분량. 붙여넣기와 파일 모두 이 상한을 따른다. */
    public static final int MAX_CONTENT_LENGTH = 600_000;
```

- `content` 필드와 그 아래 새 필드:

```java
    @Column(nullable = false, columnDefinition = "text")
    private String content;

    // 파일에서 글자를 뽑으며 놓친 것(표·그림·스캔 쪽). 한 줄에 하나. 붙여넣기는 null이다.
    @Column(length = 1000)
    private String extractionNotes;
```

- `create`:

```java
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
```

- import: `dev.iamrat.core.global.exception.CustomException`, `dev.iamrat.study.support.error.StudyErrorCode`

`StudySourceRepository`에 메서드를 더하고 import에 `java.time.LocalDateTime`을 더한다.

```java
    long countByOwnerAccountIdAndCreatedAtGreaterThanEqual(Long ownerAccountId, LocalDateTime from);
```

- [ ] **Step 4: 서비스를 바꾼다**

`StudySourceService`
- 상수:

```java
    private static final int QUESTION_LIMIT = 8;
    static final int DAILY_UPLOAD_LIMIT = 20;
    private static final int NOTES_MAX = 1000;
```

- `SourceDetail`:

```java
    public record SourceDetail(
        Long id,
        String title,
        String content,
        String questionStatus,
        int draftedQuestionCount,
        int discardedQuestionCount,
        List<String> extractionNotes,
        List<QuestionView> questions,
        String emptyReason,
        LocalDateTime createdAt
    ) {
    }
```

- 기존 `create` 메서드와 그 주석을 아래로 바꾼다.

```java
    public Long create(Long ownerAccountId, String title, String content) {
        return create(ownerAccountId, title, content, List.of());
    }

    /**
     * 자료 저장은 바로 커밋하고, 느린 LLM 질문 생성은 뒤로 넘긴다.
     * 이 메서드에 트랜잭션을 걸면 생성 작업이 커밋 전 데이터를 못 볼 수 있다.
     */
    Long create(Long ownerAccountId, String title, String content, List<String> notes) {
        ensureUploadAllowed(ownerAccountId);
        StudySource source = sourceRepository.save(
            StudySource.create(ownerAccountId, title, content, joinNotes(notes), now()));
        submit(source);
        return source.getId();
    }

    /**
     * 계정마다 하루 20개까지 올린다. 올릴 때마다 LLM을 한 번 부르므로, 가입만 하면 끝없이 돌릴 수 있는 것을 막는다.
     * ponytail: 세는 시점과 저장하는 시점 사이 경합으로 몇 개 넘을 수 있다. 정확해야 하면 계정 행 잠금이나 원자 카운터로 바꾼다.
     */
    void ensureUploadAllowed(Long ownerAccountId) {
        LocalDateTime startOfToday = now().toLocalDate().atStartOfDay();
        if (sourceRepository.countByOwnerAccountIdAndCreatedAtGreaterThanEqual(ownerAccountId, startOfToday)
            >= DAILY_UPLOAD_LIMIT) {
            throw new CustomException(StudyErrorCode.DAILY_UPLOAD_LIMIT);
        }
    }
```

- `get`의 `return new SourceDetail(...)`:

```java
        return new SourceDetail(source.getId(), source.getTitle(), source.getContent(),
            source.getQuestionStatus().name(), source.getDraftedQuestionCount(), source.getDiscardedQuestionCount(),
            notesOf(source), questions, emptyReason(source, questions), source.getCreatedAt());
```

- `now()` 위에 두 도우미를 둔다.

```java
    private static String joinNotes(List<String> notes) {
        if (notes.isEmpty()) {
            return null;
        }
        String joined = String.join("\n", notes);
        return joined.length() <= NOTES_MAX ? joined : joined.substring(0, NOTES_MAX);
    }

    private static List<String> notesOf(StudySource source) {
        String notes = source.getExtractionNotes();
        return notes == null ? List.of() : List.of(notes.split("\n"));
    }
```

- import: `dev.iamrat.core.global.exception.CustomException`, `dev.iamrat.study.support.error.StudyErrorCode`

`StudyController`의 `SourceRequest.content` 제약을 바꾸고 import에 `dev.iamrat.study.domain.StudySource`를 더한다.

```java
        @NotBlank(message = "자료 내용은 필수입니다")
        @Size(max = StudySource.MAX_CONTENT_LENGTH, message = "자료는 60만 자 이하여야 합니다")
        String content
```

- [ ] **Step 5: 테스트를 돌린다**

Run: `./gradlew :study:test`
Expected: PASS

- [ ] **Step 6: 화면과 문서를 맞춘다**

`app/src/main/resources/static/index.html`
- 올리기 textarea의 `maxlength="20000"`을 `maxlength="600000"`으로 바꾼다.
- `viewSource`의 템플릿에서 `<div class="badges" id="srcBadges"></div>` 바로 아래에 줄을 하나 넣는다.

```html
      <p class="muted" id="srcNotes"></p>
```

- `render` 함수 맨 위에 한 줄을 넣는다. 생성 중에는 2초마다 다시 그리므로 덧붙이지 않고 덮어쓴다.

```js
  $('#srcNotes').textContent = s.extractionNotes.length ? '변환하면서 놓친 것: ' + s.extractionNotes.join(' · ') : '';
```

`docs/api/README.md` Study 절
- `POST /api/study/sources` 행의 Fail 칸:
  ```markdown
  `400 VALIDATION_ERROR`; 60만 자 초과 `422 TEXT_TOO_LONG`; 오늘 20개를 이미 올림 `429 DAILY_UPLOAD_LIMIT`; 인증 `401/403`
  ```
- `SourceRequest.content` 행의 제약 칸을 `필수, 600000자 이하`로 바꾼다.
- `SourceDetail` 설명의 `discardedQuestionCount` 뒤에 아래 필드 설명을 넣는다.
  ```markdown
  `extractionNotes`(파일에서 글자를 뽑으며 놓친 것, 한 줄에 하나. 붙여넣기는 빈 목록),
  ```
- 규칙 표에 행을 더한다.
  ```markdown
  | 하루 상한 | 계정마다 오늘(Asia/Seoul) 만든 자료가 20개면 더 받지 않는다. 올릴 때마다 LLM을 한 번 부르기 때문이다. 세는 시점과 저장하는 시점 사이 경합으로 몇 개 넘을 수 있다 |
  ```

`docs/policy.md` AI Cost 절의 Current Invariants에 한 항목을 더한다.

```markdown
- 자료는 계정마다 하루 20개까지 올릴 수 있다. 올릴 때마다 LLM을 한 번 부르기 때문이다.
```

`docs/database/schema-ownership.md`
- `study_sources` 행 설명 앞에 `본문(text, 60만 자까지)과 변환하며 놓친 것(extraction_notes), `를 넣는다.
- 마이그레이션 문단에 `` `V0003`은 본문을 text로 바꾸고 extraction_notes를 더했다. ``를 붙인다.

- [ ] **Step 7: 전체 테스트를 돌리고 커밋한다**

Run: `./gradlew test`
Expected: PASS

```bash
git add -A
git commit -F - <<'EOF'
feat(study): 자료 본문 60만 자와 하루 업로드 20개 상한

- V0003으로 content를 text로 바꾸고 extraction_notes 열 추가
- 자료 본문 상한을 60만 자로 올리고 넘으면 422
- 계정마다 하루 20개까지 올리고 넘으면 429
- 상세에 변환하며 놓친 것을 줄마다 반환
- API·정책·스키마 문서 갱신
EOF
```

---

### Task 4: 형식 판별, TXT·MD, 변환 프로세스, PDF

**Files:**
- 만듦:
  - `ExtractedText.java`, `FileFormat.java`, `PlainText.java`, `PdfText.java`, `ExtractMain.java`, `UploadedFileReader.java`
  - 테스트 `FileFormatTest`, `PlainTextTest`, `PdfTextTest`, `UploadedFileReaderTest`
  - 픽스처 `PdfFixtures`, 테스트용 자식 진입점 `SleepingMain`, `GreedyMain`
- 고침: `study/build.gradle`, `StudyErrorCode`

**Interfaces:**
- Consumes: 없음(Task 3과 독립)
- Produces:
  - `UploadedFileReader.read(String filename, byte[] bytes) -> ExtractedText`(public, Spring 빈)
  - `ExtractedText(String text, List<String> notes)`(public record)
  - `FileFormat`: 이 Task에서는 `PDF`, `TEXT`. Task 5·6이 `HWP`, `HWPX`를 더한다.
  - `ExtractMain.main(String[] {format, input, output})`(public)
  - `StudyErrorCode`: `UNSUPPORTED_FILE`(400), `FILE_TOO_LARGE`(413), `TOO_MANY_PAGES`(422), `UNREADABLE_FILE`(422), `CONVERSION_TIMEOUT`(422), `CONVERSION_MEMORY_LIMIT`(422), `CONVERSION_BUSY`(503)

- [ ] **Step 1: 의존성과 오류 코드를 더한다**

`study/build.gradle`의 `dependencies` 안, `spring-boot-starter-security` 줄 아래:

```groovy
    implementation('org.apache.pdfbox:pdfbox:3.0.8') {
        // spring-jcl이 같은 commons-logging API를 준다. 둘 다 두면 같은 클래스가 겹친다.
        exclude group: 'commons-logging', module: 'commons-logging'
    }
```

`StudyErrorCode`의 enum 값 끝에 더한다(앞 값 끝의 `;`를 `,`로 바꾼다).

```java
    UNSUPPORTED_FILE(HttpStatus.BAD_REQUEST, "PDF·HWP·HWPX·TXT·MD 파일만 올릴 수 있어요"),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "파일은 20MB까지 올릴 수 있어요"),
    TOO_MANY_PAGES(HttpStatus.UNPROCESSABLE_ENTITY, "PDF는 300쪽까지 올릴 수 있어요"),
    UNREADABLE_FILE(HttpStatus.UNPROCESSABLE_ENTITY, "이 파일은 읽을 수 없어요. 암호가 걸렸거나 손상됐을 수 있어요. 텍스트 붙여넣기를 써 주세요"),
    CONVERSION_TIMEOUT(HttpStatus.UNPROCESSABLE_ENTITY, "변환이 30초를 넘어 멈췄어요. 쪽수를 줄이거나 텍스트 붙여넣기를 써 주세요"),
    CONVERSION_MEMORY_LIMIT(HttpStatus.UNPROCESSABLE_ENTITY, "파일을 풀어 보니 너무 커서 멈췄어요. 텍스트 붙여넣기를 써 주세요"),
    CONVERSION_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "다른 파일을 변환하는 중이에요. 잠시 뒤 다시 올려 주세요");
```

- [ ] **Step 2: 판별·텍스트·PDF 단위 테스트와 픽스처를 쓴다**

`study/src/test/java/dev/iamrat/study/infrastructure/extract/PdfFixtures.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/** 테스트용 PDF. Helvetica는 한글을 못 그려서 영어 문장을 쓴다. null 쪽은 글자 없는 쪽이다. */
final class PdfFixtures {

    private PdfFixtures() {
    }

    static byte[] pages(String... texts) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String text : texts) {
                PDPage page = new PDPage();
                document.addPage(page);
                if (text != null) {
                    try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                        writeText(content, text);
                    }
                }
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    static byte[] withImage(String text) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDImageXObject image = LosslessFactory.createFromImage(
                document, new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB));
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.drawImage(image, 72, 500);
                writeText(content, text);
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    static byte[] encrypted(String text) throws IOException {
        try (PDDocument document = Loader.loadPDF(pages(text)); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner-secret", "user-secret", new AccessPermission());
            policy.setEncryptionKeyLength(128);
            policy.setPreferAES(true);
            document.protect(policy);
            document.save(out);
            return out.toByteArray();
        }
    }

    private static void writeText(PDPageContentStream content, String text) throws IOException {
        content.beginText();
        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
        content.newLineAtOffset(72, 700);
        content.showText(text);
        content.endText();
    }
}
```

`FileFormatTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FileFormatTest {

    @Test
    @DisplayName("PDF는 이름이 아니라 앞 바이트로 알아본다")
    void detectsPdfByMagicBytes() throws Exception {
        assertThat(FileFormat.detect("lecture.bin", PdfFixtures.pages("hello"))).isEqualTo(FileFormat.PDF);
    }

    @Test
    @DisplayName("TXT·MD는 확장자로 고른다")
    void detectsTextByExtension() {
        byte[] text = "내용".getBytes(StandardCharsets.UTF_8);
        assertThat(FileFormat.detect("note.txt", text)).isEqualTo(FileFormat.TEXT);
        assertThat(FileFormat.detect("NOTE.MD", text)).isEqualTo(FileFormat.TEXT);
    }

    @Test
    @DisplayName("이름이 .pdf여도 내용이 PDF가 아니면, 그리고 모르는 형식이면 거절한다")
    void rejectsMismatchOrUnknown() {
        byte[] text = "내용".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> FileFormat.detect("fake.pdf", text))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
        assertThatThrownBy(() -> FileFormat.detect("slides.pptx", text))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
    }
}
```

`PlainTextTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlainTextTest {

    @Test
    @DisplayName("UTF-8로 읽고 BOM은 뗀다")
    void readsUtf8WithoutBom() {
        byte[] bytes = "\uFEFF격리 수준".getBytes(StandardCharsets.UTF_8);

        assertThat(PlainText.read(bytes).text()).isEqualTo("격리 수준");
    }

    @Test
    @DisplayName("UTF-8로 깨지면 한국어 윈도우 기본값(MS949)으로 다시 읽는다")
    void fallsBackToMs949() {
        byte[] bytes = "격리 수준".getBytes(Charset.forName("MS949"));

        assertThat(PlainText.read(bytes).text()).isEqualTo("격리 수준");
    }

    @Test
    @DisplayName("NUL 바이트가 있으면 텍스트 파일이 아니다")
    void rejectsBinary() {
        assertThatThrownBy(() -> PlainText.read(new byte[] {'a', 0, 'b'}))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
    }
}
```

`PdfTextTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfTextTest {

    @TempDir Path dir;

    private Path write(byte[] bytes) throws Exception {
        return Files.write(dir.resolve("upload.pdf"), bytes);
    }

    @Test
    @DisplayName("쪽마다 글자를 뽑고, 글자 없는 쪽은 스캔일 수 있다고 알린다")
    void extractsTextAndReportsBlankPages() throws Exception {
        ExtractedText extracted = PdfText.read(write(PdfFixtures.pages("Read committed reads committed data.", null, "Phantom reads can happen.")));

        assertThat(extracted.text()).contains("Read committed reads committed data.", "Phantom reads can happen.");
        assertThat(extracted.notes()).containsExactly("2쪽은 글자를 읽지 못했어요. 스캔한 이미지일 수 있어요");
    }

    @Test
    @DisplayName("쪽에 붙은 그림 수를 알린다")
    void reportsImages() throws Exception {
        ExtractedText extracted = PdfText.read(write(PdfFixtures.withImage("Snapshot isolation.")));

        assertThat(extracted.notes()).containsExactly("그림 1개는 빠졌어요");
    }

    @Test
    @DisplayName("300쪽을 넘으면 거절한다")
    void rejectsTooManyPages() throws Exception {
        Path file = write(PdfFixtures.pages(new String[301]));

        assertThatThrownBy(() -> PdfText.read(file))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TOO_MANY_PAGES);
    }

    @Test
    @DisplayName("열람 암호가 걸린 PDF는 읽을 수 없다고 알린다")
    void rejectsPasswordProtected() throws Exception {
        Path file = write(PdfFixtures.encrypted("Secret."));

        assertThatThrownBy(() -> PdfText.read(file))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }
}
```

`SleepingMain.java`와 `GreedyMain.java`(테스트 소스, 같은 패키지):

```java
package dev.iamrat.study.infrastructure.extract;

/** 변환 프로세스가 멈춘 상황을 흉내 낸다. */
public final class SleepingMain {

    private SleepingMain() {
    }

    public static void main(String[] args) throws InterruptedException {
        Thread.sleep(60_000);
    }
}
```

```java
package dev.iamrat.study.infrastructure.extract;

import java.util.ArrayList;
import java.util.List;

/** 변환 프로세스가 압축 폭탄으로 메모리를 다 쓰는 상황을 흉내 낸다. */
public final class GreedyMain {

    private GreedyMain() {
    }

    public static void main(String[] args) {
        List<byte[]> hoard = new ArrayList<>();
        while (true) {
            hoard.add(new byte[16 * 1024 * 1024]);
        }
    }
}
```

`UploadedFileReaderTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UploadedFileReaderTest {

    private final UploadedFileReader reader = new UploadedFileReader();

    @Test
    @DisplayName("텍스트 파일은 변환 프로세스 없이 바로 읽는다")
    void readsTextInProcess() {
        assertThat(reader.read("note.md", "# 격리 수준".getBytes(StandardCharsets.UTF_8)).text()).isEqualTo("# 격리 수준");
    }

    @Test
    @DisplayName("PDF는 변환 프로세스에서 읽어 글자와 놓친 것을 돌려받는다")
    void readsPdfThroughChildProcess() throws Exception {
        ExtractedText extracted = reader.read("lecture.pdf", PdfFixtures.withImage("Snapshot isolation."));

        assertThat(extracted.text()).contains("Snapshot isolation.");
        assertThat(extracted.notes()).containsExactly("그림 1개는 빠졌어요");
    }

    @Test
    @DisplayName("변환 프로세스가 고른 거절 사유를 그대로 전한다")
    void relaysChildRejection() throws Exception {
        assertThatThrownBy(() -> reader.read("secret.pdf", PdfFixtures.encrypted("Secret.")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }

    @Test
    @DisplayName("20MB를 넘는 파일은 변환 전에 거절한다")
    void rejectsLargeFile() {
        assertThatThrownBy(() -> reader.read("big.txt", new byte[20 * 1024 * 1024 + 1]))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.FILE_TOO_LARGE);
    }

    @Test
    @DisplayName("시간 안에 끝나지 않는 변환은 프로세스를 끝내고 알린다")
    void killsChildOnTimeout() throws Exception {
        UploadedFileReader slow = new UploadedFileReader(SleepingMain.class.getName(), Duration.ofSeconds(2), Duration.ofSeconds(1));

        assertThatThrownBy(() -> slow.read("slow.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_TIMEOUT);
    }

    @Test
    @DisplayName("변환 프로세스가 메모리 상한을 넘으면 그 프로세스만 끝나고 알린다")
    void reportsChildOutOfMemory() throws Exception {
        UploadedFileReader greedy = new UploadedFileReader(GreedyMain.class.getName(), Duration.ofSeconds(20), Duration.ofSeconds(1));

        assertThatThrownBy(() -> greedy.read("bomb.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_MEMORY_LIMIT);
    }

    @Test
    @DisplayName("다른 변환이 도는 동안 기다려도 자리가 나지 않으면 바쁘다고 알린다")
    void busyWhileAnotherConversionRuns() throws Exception {
        UploadedFileReader single = new UploadedFileReader(SleepingMain.class.getName(), Duration.ofSeconds(3), Duration.ofMillis(200));
        byte[] pdf = PdfFixtures.pages("x");
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> {
            try {
                single.read("first.pdf", pdf);
            } catch (CustomException expectedTimeout) {
                // 첫 변환은 3초 뒤 시간 초과로 끝난다.
            }
        });
        Thread.sleep(500);

        assertThatThrownBy(() -> single.read("second.pdf", pdf))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_BUSY);
        first.join();
    }
}
```

- [ ] **Step 3: 실패를 확인한다**

Run: `./gradlew :study:test --tests 'dev.iamrat.study.infrastructure.extract.*'`
Expected: FAIL(클래스가 없다)

- [ ] **Step 4: 판별·텍스트·결과 record를 만든다**

`ExtractedText.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import java.util.List;

/** 파일에서 뽑은 글자와, 뽑으며 놓친 것(한 줄에 하나). */
public record ExtractedText(String text, List<String> notes) {
}
```

`FileFormat.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.util.Locale;

/** 올린 파일의 형식. 확장자가 아니라 파일 앞 바이트로 판별하고, 텍스트만 확장자로 고른다. */
enum FileFormat {
    PDF, TEXT;

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};

    static FileFormat detect(String filename, byte[] bytes) {
        if (startsWith(bytes, PDF_MAGIC)) {
            return PDF;
        }
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".txt") || name.endsWith(".md")) {
            return TEXT;
        }
        throw new CustomException(StudyErrorCode.UNSUPPORTED_FILE);
    }

    static boolean startsWith(byte[] bytes, byte[] magic) {
        if (bytes.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (bytes[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }
}
```

`PlainText.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** TXT·MD는 라이브러리 없이 이 JVM에서 읽는다. UTF-8로 읽고, 깨지면 한국어 윈도우 기본값(MS949)으로 다시 읽는다. */
final class PlainText {

    private static final String KOREAN_WINDOWS = "MS949";

    private PlainText() {
    }

    static ExtractedText read(byte[] bytes) {
        for (byte b : bytes) {
            if (b == 0) {
                throw new CustomException(StudyErrorCode.UNSUPPORTED_FILE);
            }
        }
        String text = decode(bytes, StandardCharsets.UTF_8);
        if (text == null && Charset.isSupported(KOREAN_WINDOWS)) {
            text = decode(bytes, Charset.forName(KOREAN_WINDOWS));
        }
        if (text == null) {
            throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
        }
        return new ExtractedText(text.startsWith("\uFEFF") ? text.substring(1) : text, List.of());
    }

    private static String decode(byte[] bytes, Charset charset) {
        try {
            return charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }
}
```

- [ ] **Step 5: PDF 추출을 만든다**

`PdfText.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

/** PDF의 글자를 쪽마다 뽑는다. 변환 프로세스(ExtractMain) 안에서만 부른다. */
final class PdfText {

    static final int MAX_PAGES = 300;
    private static final int LISTED_PAGES = 10;

    private PdfText() {
    }

    static ExtractedText read(Path file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            int pages = document.getNumberOfPages();
            if (pages > MAX_PAGES) {
                throw new CustomException(StudyErrorCode.TOO_MANY_PAGES);
            }
            PDFTextStripper stripper = new PDFTextStripper();
            StringBuilder text = new StringBuilder();
            List<Integer> blankPages = new ArrayList<>();
            int images = 0;
            for (int page = 1; page <= pages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document).strip();
                if (pageText.isEmpty()) {
                    blankPages.add(page);
                } else {
                    text.append(pageText).append('\n');
                }
                images += imageCount(document.getPage(page - 1).getResources());
            }
            return new ExtractedText(text.toString(), notes(images, blankPages));
        } catch (InvalidPasswordException e) {
            throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
        }
    }

    // ponytail: 쪽에 바로 붙은 그림만 센다. 폼 XObject 안의 그림과 인라인 그림은 빠진다.
    private static int imageCount(PDResources resources) {
        if (resources == null) {
            return 0;
        }
        int count = 0;
        for (COSName name : resources.getXObjectNames()) {
            if (resources.isImageXObject(name)) {
                count++;
            }
        }
        return count;
    }

    private static List<String> notes(int images, List<Integer> blankPages) {
        List<String> notes = new ArrayList<>();
        if (images > 0) {
            notes.add("그림 " + images + "개는 빠졌어요");
        }
        if (!blankPages.isEmpty()) {
            notes.add(pageList(blankPages) + "은 글자를 읽지 못했어요. 스캔한 이미지일 수 있어요");
        }
        return notes;
    }

    private static String pageList(List<Integer> pages) {
        String shown = pages.stream().limit(LISTED_PAGES).map(String::valueOf).collect(Collectors.joining(", "));
        return pages.size() <= LISTED_PAGES ? shown + "쪽" : shown + "쪽 외 " + (pages.size() - LISTED_PAGES) + "쪽";
    }
}
```

- [ ] **Step 6: 변환 프로세스와 그것을 띄우는 쪽을 만든다**

`ExtractMain.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.core.global.exception.CustomException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/**
 * 변환 프로세스의 진입점. UploadedFileReader가 별도 JVM으로 띄운다.
 * 라이브러리가 큰 압축을 풀다 메모리를 넘기거나 끝나지 않아도 피해가 이 프로세스에서 끝난다.
 * 인자는 형식, 입력 파일, 결과 파일이다. 결과는 JSON({"text","notes"} 또는 {"error","detail"})으로 쓴다.
 * 표준 출력은 쓰지 않는다. 라이브러리 로그가 섞이기 때문이다.
 */
public final class ExtractMain {

    private static final ObjectMapper JSON = new ObjectMapper();

    private ExtractMain() {
    }

    public static void main(String[] args) throws IOException {
        FileFormat format = FileFormat.valueOf(args[0]);
        Path input = Path.of(args[1]);
        Path output = Path.of(args[2]);
        Map<String, Object> result;
        try {
            ExtractedText extracted = read(format, input);
            result = Map.of("text", extracted.text(), "notes", extracted.notes());
        } catch (CustomException rejected) {
            result = Map.of("error", rejected.getErrorCode().name(), "detail", "rejected");
        } catch (Exception unreadable) {
            result = Map.of("error", "UNREADABLE_FILE", "detail", unreadable.getClass().getName());
        }
        JSON.writeValue(output.toFile(), result);
    }

    private static ExtractedText read(FileFormat format, Path input) throws Exception {
        return switch (format) {
            case PDF -> PdfText.read(input);
            case TEXT -> throw new IllegalArgumentException("텍스트는 변환 프로세스 밖에서 읽는다");
        };
    }
}
```

`UploadedFileReader.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 올린 파일에서 글자를 뽑는다. TXT·MD는 이 JVM에서 읽고, PDF·HWP·HWPX는 별도 JVM(ExtractMain)에서 읽는다.
 * 변환 프로세스는 힙 256MB와 30초로 묶는다. 넘으면 그 프로세스만 끝난다.
 * 압축 폭탄과 라이브러리의 무한 루프는 같은 JVM 안에서는 막을 수 없어서 이렇게 나눴다.
 * 외부 DTD·엔티티 접근도 그 JVM에서만 끈다.
 */
@Slf4j
@Component
public class UploadedFileReader {

    static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    // -XX:+ExitOnOutOfMemoryError로 끝난 JVM의 종료 코드.
    private static final int OUT_OF_MEMORY_EXIT = 3;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String childMainClass;
    private final Duration timeout;
    private final Duration busyWait;
    // ponytail: 서버 전체에서 변환 하나. 인스턴스가 여럿이면 인스턴스마다 하나씩 돈다.
    private final Semaphore converting = new Semaphore(1);

    public UploadedFileReader() {
        this(ExtractMain.class.getName(), Duration.ofSeconds(30), Duration.ofSeconds(10));
    }

    UploadedFileReader(String childMainClass, Duration timeout, Duration busyWait) {
        this.childMainClass = childMainClass;
        this.timeout = timeout;
        this.busyWait = busyWait;
    }

    public ExtractedText read(String filename, byte[] bytes) {
        if (bytes.length > MAX_FILE_BYTES) {
            throw new CustomException(StudyErrorCode.FILE_TOO_LARGE);
        }
        FileFormat format = FileFormat.detect(filename, bytes);
        if (format == FileFormat.TEXT) {
            return PlainText.read(bytes);
        }
        if (!acquire()) {
            throw new CustomException(StudyErrorCode.CONVERSION_BUSY);
        }
        try {
            return convert(format, bytes);
        } finally {
            converting.release();
        }
    }

    private boolean acquire() {
        try {
            return converting.tryAcquire(busyWait.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private ExtractedText convert(FileFormat format, byte[] bytes) {
        Path input = null;
        Path output = null;
        try {
            input = Files.createTempFile("postforge-upload-", ".bin");
            output = Files.createTempFile("postforge-extract-", ".json");
            Files.write(input, bytes);
            Process process = new ProcessBuilder(command(format, input, output))
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly().waitFor();
                throw new CustomException(StudyErrorCode.CONVERSION_TIMEOUT);
            }
            if (process.exitValue() == OUT_OF_MEMORY_EXIT) {
                throw new CustomException(StudyErrorCode.CONVERSION_MEMORY_LIMIT);
            }
            if (process.exitValue() != 0) {
                log.warn("file conversion process failed. format={}, exit={}", format, process.exitValue());
                throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
            }
            return parse(format, Files.readAllBytes(output));
        } catch (IOException e) {
            log.warn("file conversion could not run. format={}, reason={}", format, e.getClass().getSimpleName());
            throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CustomException(StudyErrorCode.CONVERSION_TIMEOUT);
        } finally {
            deleteQuietly(input);
            deleteQuietly(output);
        }
    }

    private static ExtractedText parse(FileFormat format, byte[] json) throws IOException {
        JsonNode result = JSON.readTree(json);
        if (result.has("error")) {
            log.info("file conversion rejected. format={}, error={}, detail={}",
                format, result.get("error").asText(), result.path("detail").asText());
            throw new CustomException(StudyErrorCode.valueOf(result.get("error").asText()));
        }
        List<String> notes = new ArrayList<>();
        result.get("notes").forEach(note -> notes.add(note.asText()));
        return new ExtractedText(result.get("text").asText(), notes);
    }

    /** 이 앱을 띄운 방식에 맞춰 변환 프로세스를 띄운다. 클래스 경로는 지금 JVM의 것을 그대로 쓴다. */
    List<String> command(FileFormat format, Path input, Path output) {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = new ArrayList<>(List.of(java,
            "-Xmx256m", "-XX:+ExitOnOutOfMemoryError",
            // HWPX를 읽는 SAX 파서가 외부 DTD·엔티티를 따라가지 않게 한다. 앱 JVM이 아니라 이 JVM에서만 켠다.
            "-Djavax.xml.accessExternalDTD=", "-Djavax.xml.accessExternalSchema=",
            "-cp", System.getProperty("java.class.path")));
        if (launchedFromBootJar()) {
            // java -jar app.jar(실행 jar)로 띄우면 클래스가 BOOT-INF 안에 있어서 -cp만으로는 못 찾는다.
            command.add("-Dloader.main=" + childMainClass);
            command.add("org.springframework.boot.loader.launch.PropertiesLauncher");
        } else {
            command.add(childMainClass);
        }
        command.addAll(List.of(format.name(), input.toString(), output.toString()));
        return command;
    }

    private static boolean launchedFromBootJar() {
        return UploadedFileReader.class.getClassLoader().getClass().getName()
            .startsWith("org.springframework.boot.loader");
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("temporary upload file was not deleted. path={}", path.getFileName());
        }
    }
}
```

- [ ] **Step 7: 테스트를 돌린다**

Run: `./gradlew :study:test --tests 'dev.iamrat.study.infrastructure.extract.*'`
Expected: PASS. 변환 프로세스 테스트 몇 개는 JVM을 띄우느라 각각 1~3초 걸린다.

- [ ] **Step 8: 실행 jar와 이미지 배치에서도 변환 프로세스가 뜨는지 본다**

배포 이미지(`Dockerfile.runtime`)는 `java -jar application.jar`를 쓴다. 이 jar는 `jarmode=tools extract`로 풀어낸 것이고, `Class-Path`가 `lib/`를 가리킨다. 로컬 `bootJar`는 실행 jar(BOOT-INF)다. 두 경우 모두 변환 프로세스가 클래스를 찾는지 확인한다.

```bash
./gradlew :app:bootJar -PexcludeTags=integration
CHECK=$(mktemp -d)
printf '%%PDF-1.4\n' > "$CHECK/not-really.pdf"
java -cp app/build/libs/app.jar -Dloader.main=dev.iamrat.study.infrastructure.extract.ExtractMain \
  org.springframework.boot.loader.launch.PropertiesLauncher PDF "$CHECK/not-really.pdf" "$CHECK/fat.json"
cat "$CHECK/fat.json"; echo
java -Djarmode=tools -jar app/build/libs/app.jar extract --destination "$CHECK/extracted"
java -cp "$CHECK/extracted/app.jar" dev.iamrat.study.infrastructure.extract.ExtractMain PDF "$CHECK/not-really.pdf" "$CHECK/layered.json"
cat "$CHECK/layered.json"; echo
```

Expected: 두 JSON 모두 `{"error":"UNREADABLE_FILE","detail":"…"}` 꼴이다. 가짜 PDF라 읽지 못하는 게 맞다. 이 단계에서 보려는 것은 클래스를 찾았는지다. `ClassNotFoundException`이 나오면 `command()`의 실행 방식 판별을 고친다.
- `extract`가 만든 jar 이름이 `app.jar`가 아니면, 출력된 디렉터리의 jar 이름으로 바꿔 실행한다.

- [ ] **Step 9: 커밋한다**

spec은 이 계획을 쓸 때 이미 프로세스 격리에 맞춰 고쳤다. 이 Step에서 따로 고칠 것은 없다.

```bash
git add -A
git commit -F - <<'EOF'
feat(study): 파일 형식 판별과 PDF·텍스트 글자 뽑기

- 파일 앞 바이트로 PDF를, 확장자로 TXT·MD를 판별
- TXT·MD는 UTF-8, 깨지면 MS949로 읽음
- PDF는 별도 JVM 프로세스에서 쪽마다 뽑고 그림·글자 없는 쪽을 알림
- 변환 프로세스는 힙 256MB·30초로 묶고 동시에 하나만 돌림
- 오류 코드 7개 추가
EOF
```

---

### Task 5: HWP 글자 뽑기

**Files:**
- 만듦: `HwpText.java`, `ObjectNotes.java`, 테스트 `HwpTextTest`, `ObjectNotesTest`, 픽스처 `HwpFixtures`
- 고침: `study/build.gradle`, `FileFormat.java`, `ExtractMain.java`, `FileFormatTest`

**Interfaces:**
- Consumes: Task 4의 `ExtractedText`, `FileFormat.startsWith`, `ExtractMain`
- Produces:
  - `FileFormat.HWP`
  - `ObjectNotes.of(int tables, int pictures) -> List<String>`(Task 6도 쓴다)

- [ ] **Step 1: 의존성을 더하고 테스트를 쓴다**

`study/build.gradle`의 pdfbox 블록 아래:

```groovy
    implementation 'kr.dogfoot:hwplib:1.1.11'
```

`HwpFixtures.java`(테스트):

```java
package dev.iamrat.study.infrastructure.extract;

import java.io.ByteArrayOutputStream;
import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.tool.blankfilemaker.BlankFileMaker;
import kr.dogfoot.hwplib.writer.HWPWriter;

/** 테스트용 HWP. 빈 문서의 첫 문단에 글자를 넣는다. */
final class HwpFixtures {

    private HwpFixtures() {
    }

    static byte[] withText(String text) throws Exception {
        HWPFile hwp = BlankFileMaker.make();
        Paragraph paragraph = hwp.getBodyText().getSectionList().get(0).getParagraph(0);
        if (paragraph.getText() == null) {
            paragraph.createText();
        }
        paragraph.getText().addString(text);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HWPWriter.toStream(hwp, out);
        return out.toByteArray();
    }
}
```

`ObjectNotesTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ObjectNotesTest {

    @Test
    @DisplayName("표와 그림 수를 놓친 것으로 알리고, 0이면 말하지 않는다")
    void describesTablesAndPictures() {
        assertThat(ObjectNotes.of(2, 5)).containsExactly("표 2개는 줄글로 풀렸어요", "그림 5개는 빠졌어요");
        assertThat(ObjectNotes.of(0, 0)).isEmpty();
    }
}
```

`HwpTextTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HwpTextTest {

    @TempDir Path dir;

    @Test
    @DisplayName("HWP 본문 글자를 뽑는다")
    void extractsBodyText() throws Exception {
        Path file = Files.write(dir.resolve("note.hwp"), HwpFixtures.withText("트랜잭션 격리 수준은 동시에 실행되는 트랜잭션이 서로의 변경을 얼마나 보는지 정한다."));

        assertThat(HwpText.read(file).text()).contains("트랜잭션 격리 수준은 동시에 실행되는 트랜잭션이");
    }

    @Test
    @DisplayName("HWP 형식은 앞 바이트(OLE2)로 알아보고, 변환 프로세스로 읽는다")
    void readsHwpThroughUploadedFileReader() throws Exception {
        byte[] bytes = HwpFixtures.withText("팬텀 리드는 범위 조건으로 다시 읽을 때 생긴다.");

        assertThat(FileFormat.detect("x.bin", bytes)).isEqualTo(FileFormat.HWP);
        assertThat(new UploadedFileReader().read("x.hwp", bytes).text()).contains("팬텀 리드는");
    }

    @Test
    @DisplayName("OLE2지만 HWP가 아니거나 깨진 파일은 읽을 수 없다고 알린다")
    void rejectsBrokenHwp() {
        byte[] broken = new byte[4096];
        System.arraycopy(new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1}, 0, broken, 0, 8);

        assertThatThrownBy(() -> new UploadedFileReader().read("broken.hwp", broken))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }
}
```

Run: `./gradlew :study:test --tests 'dev.iamrat.study.infrastructure.extract.*'`
Expected: FAIL(`HwpText`, `ObjectNotes`, `FileFormat.HWP`가 없다)

- [ ] **Step 2: HWP 추출을 만든다**

`ObjectNotes.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import java.util.ArrayList;
import java.util.List;

/** 한글 문서에서 글자로 옮기지 못한 개체를 알림 문장으로 바꾼다. */
final class ObjectNotes {

    private ObjectNotes() {
    }

    static List<String> of(int tables, int pictures) {
        List<String> notes = new ArrayList<>();
        if (tables > 0) {
            notes.add("표 " + tables + "개는 줄글로 풀렸어요");
        }
        if (pictures > 0) {
            notes.add("그림 " + pictures + "개는 빠졌어요");
        }
        return notes;
    }
}
```

`HwpText.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import java.nio.file.Path;
import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.control.gso.ControlPicture;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.dogfoot.hwplib.tool.objectfinder.ControlFinder;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractMethod;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractor;

/** HWP(5.x)의 글자를 뽑는다. 표 안 글자는 문단 사이에 줄글로 넣는다. 변환 프로세스(ExtractMain) 안에서만 부른다. */
final class HwpText {

    private HwpText() {
    }

    static ExtractedText read(Path file) throws Exception {
        HWPFile hwp = HWPReader.fromFile(file.toFile());
        String text = TextExtractor.extract(hwp, TextExtractMethod.InsertControlTextBetweenParagraphText);
        int tables = ControlFinder.find(hwp, (control, paragraph, section) -> control instanceof ControlTable).size();
        int pictures = ControlFinder.find(hwp, (control, paragraph, section) -> control instanceof ControlPicture).size();
        return new ExtractedText(text, ObjectNotes.of(tables, pictures));
    }
}
```

`FileFormat`
- 값 목록과 판별:

```java
    PDF, HWP, TEXT;

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    // OLE2 복합 문서. HWP 5.x가 이 틀을 쓴다. 다른 OLE2(옛 .doc 등)는 변환 프로세스가 못 읽는다고 알린다.
    private static final byte[] OLE2_MAGIC = {
        (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
```

```java
        if (startsWith(bytes, PDF_MAGIC)) {
            return PDF;
        }
        if (startsWith(bytes, OLE2_MAGIC)) {
            return HWP;
        }
```

`ExtractMain.read`의 switch에 `case HWP -> HwpText.read(input);`를 더한다.

`FileFormatTest`에 테스트를 하나 더한다.

```java
    @Test
    @DisplayName("HWP는 OLE2 서명으로 알아본다")
    void detectsHwpByOle2Signature() throws Exception {
        assertThat(FileFormat.detect("lecture.dat", HwpFixtures.withText("본문"))).isEqualTo(FileFormat.HWP);
    }
```

- [ ] **Step 3: 테스트를 돌린다**

Run: `./gradlew :study:test --tests 'dev.iamrat.study.infrastructure.extract.*'`
Expected: PASS

- [ ] **Step 4: 실제 한글 문서로 표·그림 세기를 확인한다**

코드로 표가 든 HWP를 만드는 방법은 라이브러리에서 왕복이 검증되지 않았다. 그래서 표·그림 세기는 실제 파일로 한 번 확인한다.
1. 사용자에게 표와 그림이 하나씩 이상 든 `.hwp` 파일 경로를 묻는다. 사용자 본인의 문서여야 한다.
2. 받으면 아래를 돌린다.

```bash
OUT=$(mktemp -d)
./gradlew -q :app:bootJar -PexcludeTags=integration
java -cp app/build/libs/app.jar -Dloader.main=dev.iamrat.study.infrastructure.extract.ExtractMain \
  org.springframework.boot.loader.launch.PropertiesLauncher HWP "<사용자가 준 경로>" "$OUT/hwp.json"
python3 -I -c "import json,sys; r=json.load(open(sys.argv[1])); print(r.get('notes'), len(r.get('text','')))" "$OUT/hwp.json"
```

Expected: `notes`에 `표 N개는 줄글로 풀렸어요`, `그림 N개는 빠졌어요`가 문서 내용대로 나온다. 글자 수가 0보다 크다. 결과 숫자는 커밋 메시지나 문서에 남기지 않는다. 파일이 사용자 개인 자료이기 때문이다. 사용자에게 받은 파일이 없으면 이 Step을 건너뛰고, 건너뛴 사실을 보고한다.

- [ ] **Step 5: 커밋한다**

```bash
git add -A
git commit -F - <<'EOF'
feat(study): HWP 글자 뽑기

- OLE2 서명으로 HWP 판별
- hwplib으로 본문과 표 안 글자를 뽑고 표·그림 수를 알림
- 변환 프로세스에서 읽어 깨진 파일은 422
EOF
```

---

### Task 6: HWPX 글자 뽑기와 외부 엔티티 차단

**Files:**
- 만듦: `HwpxText.java`, 테스트 `HwpxTextTest`, 픽스처 `HwpxFixtures`
- 고침: `study/build.gradle`, `FileFormat.java`, `ExtractMain.java`, `FileFormatTest`

**Interfaces:**
- Consumes: Task 4의 `UploadedFileReader`(외부 엔티티를 막는 JVM 옵션), Task 5의 `ObjectNotes.of`
- Produces: `FileFormat.HWPX`

- [ ] **Step 1: 의존성을 더하고 테스트를 쓴다**

`study/build.gradle`의 hwplib 줄 아래:

```groovy
    implementation 'kr.dogfoot:hwpxlib:1.0.9'
```

`HwpxFixtures.java`(테스트):

```java
package dev.iamrat.study.infrastructure.extract;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import kr.dogfoot.hwpxlib.object.HWPXFile;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.Para;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.Run;
import kr.dogfoot.hwpxlib.tool.blankfilemaker.BlankFileMaker;
import kr.dogfoot.hwpxlib.writer.HWPXWriter;

/** 테스트용 HWPX. 문단 속성 값은 hwpxlib 빈 문서의 첫 문단에서 그대로 가져왔다. */
final class HwpxFixtures {

    private HwpxFixtures() {
    }

    static byte[] withText(String text) throws Exception {
        HWPXFile hwpx = BlankFileMaker.make();
        Para para = hwpx.sectionXMLFileList().get(0).addNewPara();
        para.idAnd("1").paraPrIDRefAnd("3").styleIDRefAnd("0").pageBreakAnd(false).columnBreakAnd(false).merged(false);
        Run run = para.addNewRun();
        run.charPrIDRef("0");
        run.addNewT().addText(text);
        return HWPXWriter.toBytes(hwpx);
    }

    /** 섹션 XML에 외부 엔티티를 심는다. 엔티티가 풀리면 /etc/hosts 내용이 글자로 나온다. */
    static byte[] withExternalEntity(String marker) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(withText(marker)));
             ZipOutputStream zip = new ZipOutputStream(out)) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                byte[] data = in.readAllBytes();
                if (entry.getName().matches("Contents/section\\d+\\.xml")) {
                    data = injectEntity(new String(data, StandardCharsets.UTF_8), marker).getBytes(StandardCharsets.UTF_8);
                }
                zip.putNextEntry(new ZipEntry(entry.getName()));
                zip.write(data);
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private static String injectEntity(String xml, String marker) {
        String doctype = "<!DOCTYPE sec [<!ENTITY leak SYSTEM \"file:///etc/hosts\">]>";
        String withDoctype = xml.startsWith("<?xml")
            ? xml.replaceFirst("\\?>", "?>" + doctype)
            : doctype + xml;
        return withDoctype.replace(marker, marker + "&leak;");
    }
}
```

`HwpxTextTest.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HwpxTextTest {

    @TempDir Path dir;

    @Test
    @DisplayName("HWPX 본문 글자를 뽑는다")
    void extractsBodyText() throws Exception {
        Path file = Files.write(dir.resolve("note.hwpx"), HwpxFixtures.withText("MVCC 스냅샷은 트랜잭션 시작 시점의 버전 묶음이다."));

        assertThat(HwpxText.read(file).text()).contains("MVCC 스냅샷은 트랜잭션 시작 시점의 버전 묶음이다.");
    }

    @Test
    @DisplayName("HWPX 형식은 zip 서명으로 알아보고, 변환 프로세스로 읽는다")
    void readsHwpxThroughUploadedFileReader() throws Exception {
        byte[] bytes = HwpxFixtures.withText("범위 조건으로 다시 읽으면 팬텀 리드가 생긴다.");

        assertThat(FileFormat.detect("x.bin", bytes)).isEqualTo(FileFormat.HWPX);
        assertThat(new UploadedFileReader().read("x.hwpx", bytes).text()).contains("팬텀 리드가 생긴다.");
    }

    @Test
    @DisplayName("외부 엔티티를 심은 HWPX는 서버 파일 내용을 흘리지 않는다")
    void doesNotResolveExternalEntities() throws Exception {
        byte[] bytes = HwpxFixtures.withExternalEntity("MARKER");

        try {
            ExtractedText extracted = new UploadedFileReader().read("leak.hwpx", bytes);
            assertThat(extracted.text()).doesNotContain("localhost");
        } catch (CustomException rejected) {
            assertThat(rejected.getErrorCode()).isEqualTo(StudyErrorCode.UNREADABLE_FILE);
        }
    }
}
```

Run: `./gradlew :study:test --tests 'dev.iamrat.study.infrastructure.extract.*'`
Expected: FAIL(`HwpxText`, `FileFormat.HWPX`가 없다)

- [ ] **Step 2: HWPX 추출을 만든다**

`HwpxText.java`:

```java
package dev.iamrat.study.infrastructure.extract;

import java.nio.file.Path;
import kr.dogfoot.hwpxlib.object.HWPXFile;
import kr.dogfoot.hwpxlib.object.common.ObjectType;
import kr.dogfoot.hwpxlib.object.content.section_xml.SectionXMLFile;
import kr.dogfoot.hwpxlib.reader.HWPXReader;
import kr.dogfoot.hwpxlib.tool.finder.ObjectFinder;
import kr.dogfoot.hwpxlib.tool.textextractor.TextExtractMethod;
import kr.dogfoot.hwpxlib.tool.textextractor.TextExtractor;
import kr.dogfoot.hwpxlib.tool.textextractor.TextMarks;

/**
 * HWPX의 글자를 뽑는다. 표 안 글자는 문단 사이에 줄글로 넣는다. 변환 프로세스(ExtractMain) 안에서만 부른다.
 * hwpxlib은 SAX 파서의 외부 엔티티를 끄지 않는다. 막는 일은 변환 프로세스의 JVM 옵션이 맡는다(UploadedFileReader).
 */
final class HwpxText {

    private HwpxText() {
    }

    static ExtractedText read(Path file) throws Exception {
        HWPXFile hwpx = HWPXReader.fromFile(file.toFile());
        // 표시를 비워 두면 문단과 칸이 붙어 버린다. 근거 문장이 이어 붙지 않게 줄바꿈과 탭을 넣는다.
        TextMarks marks = new TextMarks()
            .paraSeparatorAnd("\n").lineBreakAnd("\n").tabAnd("\t")
            .tableRowSeparatorAnd("\n").tableCellSeparatorAnd("\t");
        String text = TextExtractor.extract(hwpx, TextExtractMethod.InsertControlTextBetweenParagraphText, false, marks);
        int tables = 0;
        int pictures = 0;
        for (SectionXMLFile section : hwpx.sectionXMLFileList().items()) {
            tables += ObjectFinder.find(section, (object, path) -> object._objectType() == ObjectType.hp_tbl, false).length;
            pictures += ObjectFinder.find(section, (object, path) -> object._objectType() == ObjectType.hp_pic, false).length;
        }
        return new ExtractedText(text, ObjectNotes.of(tables, pictures));
    }
}
```

`FileFormat`
- 값과 서명:

```java
    PDF, HWP, HWPX, TEXT;
```

```java
    // zip. HWPX가 이 틀을 쓴다. 다른 zip(docx 등)은 변환 프로세스가 mimetype을 보고 못 읽는다고 알린다.
    private static final byte[] ZIP_MAGIC = {'P', 'K', 3, 4};
```

- 판별(`OLE2_MAGIC` 검사 다음):

```java
        if (startsWith(bytes, ZIP_MAGIC)) {
            return HWPX;
        }
```

`ExtractMain.read`의 switch에 `case HWPX -> HwpxText.read(input);`를 더한다.

`FileFormatTest`에 테스트를 더한다.

```java
    @Test
    @DisplayName("HWPX는 zip 서명으로 알아본다")
    void detectsHwpxByZipSignature() throws Exception {
        assertThat(FileFormat.detect("lecture.dat", HwpxFixtures.withText("본문"))).isEqualTo(FileFormat.HWPX);
    }
```

- [ ] **Step 3: 테스트를 돌린다**

Run: `./gradlew :study:test --tests 'dev.iamrat.study.infrastructure.extract.*'`
Expected: PASS. 외부 엔티티 테스트는 `UNREADABLE_FILE`로 끝나는 것이 정상이다. JDK가 `accessExternalDTD` 제한 때문에 `file` 접근을 거절하기 때문이다.

- [ ] **Step 4: 커밋한다**

```bash
git add -A
git commit -F - <<'EOF'
feat(study): HWPX 글자 뽑기와 외부 엔티티 차단 확인

- zip 서명으로 HWPX 판별, hwpxlib으로 본문과 표 안 글자를 뽑음
- 문단·칸 구분 기호를 넣어 근거 문장이 이어 붙지 않게 함
- 외부 엔티티를 심은 파일이 서버 파일 내용을 흘리지 않는지 테스트
EOF
```

---

### Task 7: 파일 업로드 API

**Files:**
- 만듦: `app/src/test/java/dev/iamrat/app/StudyUploadEndpointTest.java`
- 고침:
  - study: `StudySourceService`, `StudyController`, `StudyErrorCode`, `StudyFlowTest`
  - core·support: `core/.../CommonErrorCode.java`, `support/.../ExceptionResponseHandler.java`, `support/src/test/.../ExceptionResponseHandlerTest.java`
  - app: `app/src/main/resources/application.yml`
- 문서: `README.md`, `docs/api/README.md`, `docs/architecture/flows.md`, `docs/architecture/module-dependencies.md`

**Interfaces:**
- Consumes:
  - Task 3의 `create(Long, String, String, List<String>)`, `ensureUploadAllowed`
  - Task 4~6의 `UploadedFileReader.read`
- Produces:
  - `StudySourceService(StudySourceRepository, StudyQuestionRepository, StudyAssistant, UploadedFileReader, TransactionTemplate, Executor, Clock)`(생성자 순서)
  - `StudySourceService.createFromFile(Long ownerAccountId, String title, String filename, byte[] bytes) -> Long`
  - `POST /api/study/sources/files`(multipart `file`, `title`)
  - `StudyErrorCode.NO_TEXT_FOUND`(422)
  - `CommonErrorCode.PAYLOAD_TOO_LARGE`(413)

- [ ] **Step 1: 서비스 테스트를 쓴다**

`StudyFlowTest`
- 필드에 `@Autowired private UploadedFileReader fileReader;`를 더한다.
- `duplicateGenerationJobsSaveQuestionsOnce`의 생성자 호출을 `new StudySourceService(sourceRepository, questionRepository, assistant, fileReader, transactionTemplate, queued::add, clock)`로 바꾼다.
- import: `dev.iamrat.study.infrastructure.extract.UploadedFileReader`, `java.nio.charset.StandardCharsets`
- 아래 테스트들을 더한다.

```java
    @Test
    @DisplayName("파일을 올리면 뽑은 글자로 문서를 만들고, 제목을 비우면 파일 이름을 쓴다")
    void createsDocumentFromFile() {
        Long sourceId = sources.createFromFile(me, " ", "C:\\notes\\격리 수준.md",
            CONTENT.getBytes(StandardCharsets.UTF_8));

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.title()).isEqualTo("격리 수준");
        assertThat(detail.content()).contains("커밋된 데이터만 읽는다");
    }

    @Test
    @DisplayName("글자가 하나도 없는 파일은 문서로 만들지 않는다")
    void rejectsFileWithoutText() {
        assertThatThrownBy(() -> sources.createFromFile(me, null, "empty.txt", "  \n ".getBytes(StandardCharsets.UTF_8)))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.NO_TEXT_FOUND);
    }

    @Test
    @DisplayName("하루 상한을 넘으면 파일을 읽기 전에 거절한다")
    void dailyLimitIsCheckedBeforeReadingFile() {
        for (int i = 0; i < 20; i++) {
            sources.create(me, "자료 " + i, CONTENT);
        }

        assertThatThrownBy(() -> sources.createFromFile(me, null, "unknown.bin", new byte[] {1, 2, 3}))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.DAILY_UPLOAD_LIMIT);
    }
```

마지막 테스트는 순서를 증명한다. 파일을 먼저 읽었다면 `UNSUPPORTED_FILE`이 났을 것이다.

Run: `./gradlew :study:compileTestJava`
Expected: FAIL(`createFromFile`, `NO_TEXT_FOUND`가 없다)

- [ ] **Step 2: 서비스와 컨트롤러를 바꾼다**

`StudyErrorCode`의 enum 값 끝에 더한다(앞 값 끝의 `;`를 `,`로 바꾼다).

```java
    NO_TEXT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, "파일에서 글자를 찾지 못했어요. 스캔한 이미지라면 글자를 읽을 수 없어요");
```

`StudySourceService`
- 필드 `private final UploadedFileReader fileReader;`를 `studyAssistant` 다음에 두고, 생성자 인자도 같은 자리(`StudyAssistant studyAssistant, UploadedFileReader fileReader,`)에 둔다.
- import: `dev.iamrat.study.infrastructure.extract.ExtractedText`, `dev.iamrat.study.infrastructure.extract.UploadedFileReader`
- 상수: `private static final int TITLE_MAX = 100;`
- 메서드(공개 `create` 아래):

```java
    /** 하루 상한을 먼저 본 뒤 파일을 읽는다. 상한을 넘은 요청이 변환 프로세스를 띄우지 않게 한다. */
    public Long createFromFile(Long ownerAccountId, String title, String filename, byte[] bytes) {
        ensureUploadAllowed(ownerAccountId);
        ExtractedText extracted = fileReader.read(filename, bytes);
        if (extracted.text().isBlank()) {
            throw new CustomException(StudyErrorCode.NO_TEXT_FOUND);
        }
        return create(ownerAccountId, titleOf(title, filename), extracted.text(), extracted.notes());
    }

    // 제목을 비우면 파일 이름에서 경로와 확장자를 뗀 것을 쓴다.
    private static String titleOf(String title, String filename) {
        String chosen = title != null && !title.isBlank() ? title.strip()
            : filename == null ? "" : filename.replaceAll(".*[/\\\\]", "").replaceAll("\\.[^.]+$", "").strip();
        if (chosen.isEmpty()) {
            chosen = "올린 문서";
        }
        return chosen.length() <= TITLE_MAX ? chosen : chosen.substring(0, TITLE_MAX);
    }
```

`StudyController`
- 메서드:

```java
    @PostMapping(value = "/sources/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IdResponse> uploadSource(
        @RequestParam("file") MultipartFile file,
        @RequestParam(value = "title", required = false) String title,
        @AuthenticationPrincipal UserPrincipal user
    ) throws IOException {
        Long id = sourceService.createFromFile(user.getAccountId(), title, file.getOriginalFilename(), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(new IdResponse(id));
    }
```

- import: `java.io.IOException`, `org.springframework.http.MediaType`, `org.springframework.web.bind.annotation.RequestParam`, `org.springframework.web.multipart.MultipartFile`

- [ ] **Step 3: 서비스 테스트를 돌린다**

Run: `./gradlew :study:test`
Expected: PASS

- [ ] **Step 4: multipart 상한과 413 응답을 맞춘다**

`app/src/main/resources/application.yml`의 `spring:` 아래, `lifecycle:` 블록 다음:

```yaml
  servlet:
    multipart:
      # 업로드 상한(spec). 넘으면 컨트롤러 전에 MaxUploadSizeExceededException → 413이다.
      max-file-size: 20MB
      max-request-size: 21MB
```

`core/src/main/java/dev/iamrat/core/global/error/CommonErrorCode.java`의 `TOO_MANY_REQUESTS` 앞에 더한다.

```java
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "요청 크기가 너무 큽니다"),
```

`support/src/main/java/dev/iamrat/support/web/ExceptionResponseHandler.java`
- `handleMediaTypeNotSupported` 다음에 두 처리기를 넣는다.

```java
    // multipart 상한(spring.servlet.multipart)을 넘으면 컨트롤러 전에 난다. 아래 Exception 처리가 500으로 바꾸지 않게 먼저 잡는다.
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        log.warn("MaxUploadSizeExceededException: maxUploadSize={}", e.getMaxUploadSize());
        return buildErrorResponse(CommonErrorCode.PAYLOAD_TOO_LARGE);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> handleMissingServletRequestPart(MissingServletRequestPartException e) {
        log.warn("MissingServletRequestPartException: part={}", e.getRequestPartName());
        return buildErrorResponse(CommonErrorCode.INVALID_INPUT);
    }
```

- import: `org.springframework.web.multipart.MaxUploadSizeExceededException`, `org.springframework.web.multipart.support.MissingServletRequestPartException`

`support/src/test/java/dev/iamrat/support/web/ExceptionResponseHandlerTest.java`에 테스트 둘을 더한다. 다른 테스트처럼 `handler`를 직접 부른다.

```java
    @Test
    void handleMaxUploadSizeExceeded_returnsPayloadTooLarge() {
        ResponseEntity<ErrorResponse> response = handler.handleMaxUploadSizeExceeded(
            new MaxUploadSizeExceededException(20L * 1024 * 1024));

        assertThat(response.getStatusCode().value()).isEqualTo(413);
        assertThat(response.getBody().getError()).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    @Test
    void handleMissingServletRequestPart_returnsBadRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleMissingServletRequestPart(
            new MissingServletRequestPartException("file"));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
    }
```

같은 파일에 import 두 줄을 더한다.

- [ ] **Step 5: 엔드포인트 통합 테스트를 쓴다**

`app/src/test/java/dev/iamrat/app/StudyUploadEndpointTest.java`:

```java
package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.auth.account.application.AccountCommandService;
import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.auth.security.infrastructure.principal.AccountAuthorityMapper;
import dev.iamrat.auth.token.application.TokenIssuer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** 실제 보안·예외 처리 구성으로 파일 업로드 엔드포인트를 부른다. */
@Tag("integration")
@Testcontainers
@SpringBootTest(properties = {
    "spring.config.import=optional:classpath:application-monitoring.yml",
    // 업로드 뒤 비동기 문제 생성이 로컬 LLM에 닿지 않게 닫힌 포트를 준다.
    "LLM_CHAT_BASE_URL=http://127.0.0.1:9"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudyUploadEndpointTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private AccountCommandService accountCommandService;
    @Autowired private TokenIssuer tokenIssuer;
    @Autowired private ObjectMapper objectMapper;

    private String bearer;

    @BeforeEach
    void signIn() {
        String suffix = Long.toString(System.nanoTime(), 36);
        Account account = accountCommandService.createGeneralAccount(
            "up" + suffix, "Upload1234!", "up" + suffix + "@test.local", "업" + suffix.substring(0, 6));
        bearer = "Bearer " + tokenIssuer.generateAccessToken(account.getId(), AccountAuthorityMapper.toAuthorityNames(account));
    }

    @Test
    @DisplayName("마크다운 파일을 올리면 201과 함께 그 글자로 문서가 생긴다")
    void uploadsMarkdownFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "격리 수준.md", "text/markdown",
            "READ COMMITTED는 커밋된 데이터만 읽는다.".getBytes(StandardCharsets.UTF_8));

        MvcResult created = mockMvc.perform(multipart("/api/study/sources/files").file(file).header(AUTHORIZATION, bearer))
            .andReturn();
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        JsonNode detail = objectMapper.readTree(mockMvc.perform(get("/api/study/sources/{id}", id).header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getContentAsString());
        assertThat(detail.get("title").asText()).isEqualTo("격리 수준");
    }

    @Test
    @DisplayName("모르는 형식은 400, 20MB를 넘으면 413이다")
    void rejectsUnsupportedAndLargeFiles() throws Exception {
        MockMultipartFile slides = new MockMultipartFile("file", "slides.pptx", "application/octet-stream", new byte[] {1, 2, 3});
        MockMultipartFile big = new MockMultipartFile("file", "big.txt", "text/plain", new byte[20 * 1024 * 1024 + 1]);

        assertThat(mockMvc.perform(multipart("/api/study/sources/files").file(slides).header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(mockMvc.perform(multipart("/api/study/sources/files").file(big).header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getStatus()).isEqualTo(413);
    }

    @Test
    @DisplayName("파일 없이 보내면 400이다")
    void rejectsMissingFilePart() throws Exception {
        assertThat(mockMvc.perform(multipart("/api/study/sources/files").header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getStatus()).isEqualTo(400);
    }
}
```

MockMvc는 서블릿 컨테이너의 multipart 상한을 거치지 않는다. 그래서 20MB 초과는 `UploadedFileReader`의 `FILE_TOO_LARGE`(413)로 막히는지 확인한다. 컨테이너 상한(`MaxUploadSizeExceededException`)은 Step 4의 처리기 테스트가 맡는다.

Run: `./gradlew :app:test --tests dev.iamrat.app.StudyUploadEndpointTest :support:test`
Expected: PASS

- [ ] **Step 6: 문서를 고친다**

`README.md`
- 학습 행:
  ```markdown
  | 학습 | 파일(PDF·HWP·HWPX·TXT·MD)·텍스트 업로드, 근거 문장 검증 문제(LLM 초안 중 근거가 자료에 그대로 있는 것만 남김) (`/`) |
  ```
- Tech Stack 표에 행을 더한다.
  ```markdown
  | 파일 변환 | PDFBox 3.0.8, hwplib 1.1.11, hwpxlib 1.0.9. 별도 JVM 프로세스(힙 256MB, 30초)에서 실행 |
  ```
- `## Docker And Deployment` 절 끝에 문단을 넣는다.
  ```markdown
  파일 변환은 업로드 하나마다 별도 JVM(`-Xmx256m`)을 잠깐 띄운다. 앱 컨테이너 메모리에는 앱 힙(`MaxRAMPercentage=75`) 밖으로 400MB 정도 여유를 둔다. 여유가 없으면 변환 중에 컨테이너가 메모리 제한에 걸린다.
  ```

`docs/api/README.md` Study 절
- 엔드포인트 표에 행을 더한다.
  ```markdown
  | `POST /api/study/sources/files` | USER | multipart `file` 필수, `title` 선택(비우면 파일 이름) — 글자를 뽑을 파일 | `201 IdResponse`; 상태는 `GENERATING` | 모르는 형식·NUL이 든 텍스트 `400 UNSUPPORTED_FILE`; `file` 없음 `400 INVALID_INPUT`; 20MB 초과 `413 FILE_TOO_LARGE`(서블릿 상한에 먼저 걸리면 `413 PAYLOAD_TOO_LARGE`); 300쪽 초과 `422 TOO_MANY_PAGES`; 암호·손상 `422 UNREADABLE_FILE`; 30초 초과 `422 CONVERSION_TIMEOUT`; 변환 메모리 초과 `422 CONVERSION_MEMORY_LIMIT`; 글자 없음 `422 NO_TEXT_FOUND`; 60만 자 초과 `422 TEXT_TOO_LONG`; 오늘 20개를 이미 올림 `429 DAILY_UPLOAD_LIMIT`; 다른 변환 중 `503 CONVERSION_BUSY` |
  ```
- 규칙 표에 행을 더한다.
  ```markdown
  | 글자 뽑기 | 형식은 파일 앞 바이트로 판별한다(PDF `%PDF-`, HWP OLE2 서명, HWPX zip). 텍스트만 확장자(`.txt`·`.md`)로 고르고 UTF-8로 읽는다. 깨지면 MS949로 읽는다. PDF·HWP·HWPX는 별도 JVM 프로세스(힙 256MB, 30초, 외부 DTD·엔티티 차단)에서 읽고, 서버 전체에서 한 번에 하나만 변환한다(10초 기다려도 자리가 없으면 503). 표는 줄글로 풀고, 빠진 그림·표 수와 글자 없는 쪽(스캔일 수 있음)을 `extractionNotes`로 알린다. 원본 파일은 저장하지 않는다 |
  ```

`docs/architecture/flows.md`의 Study 절
- 그림 맨 위에 두 줄을 더한다.
  ```text
  파일 업로드 -> 하루 상한 -> 형식 판별 -> (TXT·MD) 이 JVM에서 읽기
                                       -> (PDF·HWP·HWPX) 변환 프로세스(별도 JVM, 256MB·30초) -> 글자 + 놓친 것
  ```
- 항목을 하나 더한다.
  ```markdown
  - 파일 변환을 별도 JVM으로 나눈 이유: PDFBox의 메모리 설정은 스트림 디코딩에 걸리지 않고, hwplib은 깨진 레코드에서 끝나지 않을 수 있다. 같은 JVM 안에서는 압축 폭탄과 무한 루프를 멈출 수 없다. 변환 프로세스는 힙 256MB와 30초로 묶고 외부 DTD·엔티티 접근을 끈다. 변환은 서버 전체에서 한 번에 하나다(인스턴스 하나 전제).
  ```

`docs/architecture/module-dependencies.md`의 비자명한 선언 표에 행을 더한다.

```markdown
| `study`의 PDFBox는 `commons-logging`을 뺀다 | Spring의 `spring-jcl`이 같은 `org.apache.commons.logging` API를 준다. 둘 다 두면 같은 클래스가 겹친다. |
```

- [ ] **Step 7: 전체 테스트를 돌리고 커밋한다**

Run: `./gradlew test`
Expected: PASS

```bash
git add -A
git commit -F - <<'EOF'
feat(study): 파일 업로드 엔드포인트 추가

- POST /api/study/sources/files로 PDF·HWP·HWPX·TXT·MD 업로드
- 하루 상한을 먼저 보고 파일을 읽으며, 글자가 없으면 422
- 제목을 비우면 파일 이름에서 경로·확장자를 뗀 것을 씀
- multipart 상한 20MB, 넘으면 413, file 파트가 없으면 400
- README·API·흐름·모듈 문서 갱신
EOF
```
