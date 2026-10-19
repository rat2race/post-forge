package dev.iamrat.postforge.comment;

import dev.iamrat.postforge.common.PageResponse;
import dev.iamrat.postforge.like.LikeResponse;
import dev.iamrat.postforge.like.LikeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/posts/{postId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;
    private final LikeService likeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse create(
        @PathVariable Long postId,
        @AuthenticationPrincipal Long accountId,
        @Valid @RequestBody CommentRequest request
    ) {
        return commentService.create(postId, accountId, request.parentId(), request.content());
    }

    // 작성 순으로 고정한다. 화면은 답글을 부모 아래에 다시 묶는다.
    @GetMapping
    public PageResponse<CommentResponse> list(
        @PathVariable Long postId,
        @AuthenticationPrincipal Long accountId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return commentService.list(postId, accountId, Math.max(page, 0), Math.clamp(size, 1, 100));
    }

    @PutMapping("/{commentId}")
    public CommentResponse update(
        @PathVariable Long postId,
        @PathVariable Long commentId,
        @AuthenticationPrincipal Long accountId,
        @Valid @RequestBody CommentRequest request
    ) {
        return commentService.update(postId, commentId, accountId, request.content());
    }

    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
        @PathVariable Long postId,
        @PathVariable Long commentId,
        @AuthenticationPrincipal Long accountId
    ) {
        commentService.delete(postId, commentId, accountId);
    }

    @PostMapping("/{commentId}/like")
    public LikeResponse like(
        @PathVariable Long postId,
        @PathVariable Long commentId,
        @AuthenticationPrincipal Long accountId
    ) {
        return likeService.likeComment(postId, commentId, accountId);
    }

    @DeleteMapping("/{commentId}/like")
    public LikeResponse unlike(
        @PathVariable Long postId,
        @PathVariable Long commentId,
        @AuthenticationPrincipal Long accountId
    ) {
        return likeService.unlikeComment(postId, commentId, accountId);
    }

    /** 수정할 때 parentId는 무시한다. */
    public record CommentRequest(
        Long parentId,

        @NotBlank(message = "댓글 내용은 필수입니다")
        @Size(min = 2, max = 500, message = "댓글은 2-500자여야 합니다")
        String content
    ) {
    }
}
