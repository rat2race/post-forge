package dev.iamrat.postforge.post;

import dev.iamrat.postforge.auth.AccountService;
import dev.iamrat.postforge.common.BusinessException;
import dev.iamrat.postforge.common.ErrorCode;
import dev.iamrat.postforge.common.PageResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final AccountService accountService;

    @Transactional
    public PostResponse create(Long accountId, String title, String content) {
        String nickname = accountService.getNickname(accountId);
        Post post = postRepository.save(new Post(accountId, nickname, title, content));
        return PostResponse.of(post, false);
    }

    public PageResponse<PostSummary> list(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Post> posts = keyword == null || keyword.isBlank()
            ? postRepository.findAll(pageable)
            : postRepository.search(keyword.trim(), pageable);
        Map<Long, Long> commentCounts = countComments(posts.getContent());
        return PageResponse.from(posts.map(post -> PostSummary.of(post, commentCounts.getOrDefault(post.getId(), 0L))));
    }

    public PostResponse read(Long postId, Long accountId) {
        return toResponse(getPost(postId), accountId);
    }

    @Transactional
    public PostResponse update(Long postId, Long accountId, String title, String content) {
        Post post = getOwnedPost(postId, accountId);
        post.update(title, content);
        // modified_at은 flush 때 정해진다. 응답에 새 값을 싣기 위해 먼저 flush한다.
        postRepository.flush();
        return toResponse(post, accountId);
    }

    // 댓글·좋아요는 FK ON DELETE CASCADE로 DB가 함께 지운다.
    @Transactional
    public void delete(Long postId, Long accountId) {
        postRepository.delete(getOwnedPost(postId, accountId));
    }

    private Post getPost(Long postId) {
        return postRepository.findById(postId)
            .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
    }

    private Post getOwnedPost(Long postId, Long accountId) {
        Post post = getPost(postId);
        if (!post.isWrittenBy(accountId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return post;
    }

    private PostResponse toResponse(Post post, Long accountId) {
        return PostResponse.of(post, false);
    }

    private Map<Long, Long> countComments(List<Post> posts) {
        if (posts.isEmpty()) {
            return Map.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        return postRepository.countComments(postIds).stream()
            .collect(Collectors.toMap(row -> ((Number) row[0]).longValue(), row -> ((Number) row[1]).longValue()));
    }
}
