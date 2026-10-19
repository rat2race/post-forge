package dev.iamrat.study.presentation;

import dev.iamrat.core.account.UserPrincipal;
import dev.iamrat.core.openapi.OpenApiSecurityPolicy;
import dev.iamrat.study.application.StudyPracticeService;
import dev.iamrat.study.application.StudyPracticeService.AnswerResult;
import dev.iamrat.study.application.StudySourceService;
import dev.iamrat.study.application.StudySourceService.SourceDetail;
import dev.iamrat.study.application.StudySourceService.SourceSummary;
import dev.iamrat.study.domain.StudySource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/study")
@OpenApiSecurityPolicy(OpenApiSecurityPolicy.Scheme.JWT)
@RequiredArgsConstructor
public class StudyController {

    private final StudySourceService sourceService;
    private final StudyPracticeService practiceService;

    public record SourceRequest(
        @NotBlank(message = "제목은 필수입니다")
        @Size(max = 100, message = "제목은 100자 이하여야 합니다")
        String title,
        @NotBlank(message = "자료 내용은 필수입니다")
        @Size(max = StudySource.MAX_CONTENT_LENGTH, message = "자료는 60만 자 이하여야 합니다")
        String content
    ) {
    }

    public record AnswerRequest(
        @Size(max = 200, message = "답은 200자 이하여야 합니다")
        String answer
    ) {
    }

    public record IdResponse(Long id) {
    }

    @PostMapping("/sources")
    public ResponseEntity<IdResponse> createSource(
        @RequestBody @Valid SourceRequest request,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        Long id = sourceService.create(user.getAccountId(), request.title(), request.content());
        return ResponseEntity.status(HttpStatus.CREATED).body(new IdResponse(id));
    }

    @PostMapping(value = "/sources/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IdResponse> uploadSource(
        @RequestParam("file") MultipartFile file,
        @RequestParam(value = "title", required = false) String title,
        @AuthenticationPrincipal UserPrincipal user
    ) throws IOException {
        Long id = sourceService.createFromFile(user.getAccountId(), title, file.getOriginalFilename(), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(new IdResponse(id));
    }

    @GetMapping("/sources")
    public List<SourceSummary> getSources(@AuthenticationPrincipal UserPrincipal user) {
        return sourceService.list(user.getAccountId());
    }

    @GetMapping("/sources/{sourceId:\\d+}")
    public SourceDetail getSource(@PathVariable Long sourceId, @AuthenticationPrincipal UserPrincipal user) {
        return sourceService.get(user.getAccountId(), sourceId);
    }

    @DeleteMapping("/sources/{sourceId:\\d+}")
    public ResponseEntity<Void> deleteSource(@PathVariable Long sourceId, @AuthenticationPrincipal UserPrincipal user) {
        sourceService.delete(user.getAccountId(), sourceId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/questions/{questionId:\\d+}/answers")
    public AnswerResult answer(
        @PathVariable Long questionId,
        @RequestBody @Valid AnswerRequest request,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        return practiceService.answer(user.getAccountId(), questionId, request.answer());
    }
}
