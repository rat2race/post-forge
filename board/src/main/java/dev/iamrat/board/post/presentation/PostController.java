package dev.iamrat.board.post.presentation;

import dev.iamrat.board.post.application.PostSummary;
import dev.iamrat.board.post.application.PostDetail;
import dev.iamrat.board.like.application.LikeResult;
import dev.iamrat.board.post.application.PostCommandService;
import dev.iamrat.board.post.application.PostInteractionService;
import dev.iamrat.board.post.application.PostQueryService;
import dev.iamrat.board.support.web.SortKeys;
import dev.iamrat.core.global.dto.PageResponse;
import dev.iamrat.core.account.UserPrincipal;
import jakarta.validation.Valid;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/posts")
public class PostController {

    private static final Set<String> SORT_KEYS = Set.of("createdAt", "views", "likeCount");

    private final PostCommandService postCommandService;
    private final PostQueryService postQueryService;
    private final PostInteractionService postInteractionService;

    @PostMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<PostSummary> createPost(
        @RequestBody @Valid PostRequest postRequest,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        PostSummary savedPost = postCommandService.savePost(
            postRequest.title(),
            postRequest.content(),
            postRequest.tags(),
            accountId(user)
        );

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(savedPost);
    }

    @GetMapping
    public ResponseEntity<PageResponse<PostDetail>> getPosts(
        @RequestParam(required = false) String keyword,
        @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        SortKeys.require(pageable, SORT_KEYS);
        Long accountId = optionalAccountId(user);

        Page<PostDetail> posts = postQueryService.getPosts(keyword, pageable, accountId);

        return ResponseEntity.ok(PageResponse.from(posts));
    }

    @GetMapping("/{postId:\\d+}")
    public ResponseEntity<PostDetail> getPost(
        @PathVariable("postId") Long postId,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        Long accountId = optionalAccountId(user);
        PostDetail post = postQueryService.readPost(postId, accountId);

        return ResponseEntity.ok(post);
    }

    @PutMapping("/{postId:\\d+}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER') and @postCommandService.isOwner(#postId, principal.accountId)")
    public ResponseEntity<PostSummary> updatePost(
        @PathVariable("postId") Long postId,
        @RequestBody @Valid PostRequest postRequest
    ) {
        PostSummary modifiedPost = postCommandService.updatePost(
            postId,
            postRequest.title(),
            postRequest.content(),
            postRequest.tags()
        );

        return ResponseEntity.ok(modifiedPost);
    }

    @DeleteMapping("/{postId:\\d+}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER') and @postCommandService.isOwner(#postId, principal.accountId)")
    public ResponseEntity<Void> deletePost(
        @PathVariable("postId") Long postId
    ) {
        postCommandService.deletePost(postId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{postId:\\d+}/like")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<LikeResult> likePost(
        @PathVariable("postId") Long postId,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        LikeResult likeStatus = postInteractionService.likePost(postId, accountId(user));

        return ResponseEntity.ok(likeStatus);
    }

    @DeleteMapping("/{postId:\\d+}/like")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<LikeResult> unlikePost(
        @PathVariable("postId") Long postId,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        LikeResult likeStatus = postInteractionService.unlikePost(postId, accountId(user));

        return ResponseEntity.ok(likeStatus);
    }

    private static Long optionalAccountId(UserPrincipal user) {
        return user != null ? accountId(user) : null;
    }

    private static Long accountId(UserPrincipal user) {
        return user.getAccountId();
    }
}
