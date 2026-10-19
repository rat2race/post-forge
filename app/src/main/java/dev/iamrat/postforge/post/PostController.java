package dev.iamrat.postforge.post;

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
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final LikeService likeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse create(@AuthenticationPrincipal Long accountId, @Valid @RequestBody PostRequest request) {
        return postService.create(accountId, request.title(), request.content());
    }

    // 정렬은 최신순으로 고정한다. sort를 받지 않으므로 없는 속성으로 정렬하려다 500이 나는 경로가 없다.
    @GetMapping
    public PageResponse<PostSummary> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return postService.list(keyword, Math.max(page, 0), Math.clamp(size, 1, 100));
    }

    @GetMapping("/{postId}")
    public PostResponse read(@PathVariable Long postId, @AuthenticationPrincipal Long accountId) {
        return postService.read(postId, accountId);
    }

    @PutMapping("/{postId}")
    public PostResponse update(
        @PathVariable Long postId,
        @AuthenticationPrincipal Long accountId,
        @Valid @RequestBody PostRequest request
    ) {
        return postService.update(postId, accountId, request.title(), request.content());
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long postId, @AuthenticationPrincipal Long accountId) {
        postService.delete(postId, accountId);
    }

    @PostMapping("/{postId}/like")
    public LikeResponse like(@PathVariable Long postId, @AuthenticationPrincipal Long accountId) {
        return likeService.likePost(postId, accountId);
    }

    @DeleteMapping("/{postId}/like")
    public LikeResponse unlike(@PathVariable Long postId, @AuthenticationPrincipal Long accountId) {
        return likeService.unlikePost(postId, accountId);
    }

    public record PostRequest(
        @NotBlank(message = "제목은 필수입니다")
        @Size(min = 2, max = 100, message = "제목은 2-100자여야 합니다")
        String title,

        @NotBlank(message = "내용은 필수입니다")
        @Size(min = 10, max = 10000, message = "내용은 10-10000자여야 합니다")
        String content
    ) {
    }
}
