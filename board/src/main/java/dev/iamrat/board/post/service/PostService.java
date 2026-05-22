package dev.iamrat.board.post.service;

import dev.iamrat.board.support.error.BoardErrorCode;
import dev.iamrat.core.board.post.PostCategory;
import dev.iamrat.board.comment.service.CommentService;
import dev.iamrat.board.file.entity.PostFile;
import dev.iamrat.board.file.repository.FileRepository;
import dev.iamrat.board.like.dto.LikeResponse;
import dev.iamrat.board.like.post.service.PostLikeService;
import dev.iamrat.board.like.support.LikeRequestGuard;
import dev.iamrat.board.post.dto.PostDetailResponse;
import dev.iamrat.board.post.dto.PostSummaryResponse;
import dev.iamrat.board.post.entity.Post;
import dev.iamrat.core.account.AccountProfileReader;
import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.board.post.repository.PostRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final PostLikeService postLikeService;
    private final LikeRequestGuard likeRequestGuard;
    private final CommentService commentService;
    private final FileRepository fileRepository;
    private final ViewCountService viewCountService;
    private final AccountProfileReader accountProfileReader;

    @Transactional
    public PostSummaryResponse savePost(String title, String content, Long accountId, List<Long> fileIds) {
        if (accountId == null) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }
        String nickname = accountProfileReader.getProfile(accountId).nickname();

        Post newPost = Post.builder()
            .title(title)
            .content(content)
            .category(PostCategory.GENERAL)
            .accountId(accountId)
            .nickname(nickname)
            .build();

        postRepository.save(newPost);
        linkFiles(newPost, fileIds);

        return PostSummaryResponse.from(newPost);
    }

    public Page<PostDetailResponse> getPosts(Pageable pageable, Long accountId) {
        Page<Post> posts = postRepository.findAll(pageable);
        return toDetailPage(posts, pageable, accountId);
    }

    public Page<PostDetailResponse> searchPosts(String keyword, Pageable pageable, Long accountId) {
        Page<Post> posts = postRepository.findByKeyword(keyword, pageable);
        return toDetailPage(posts, pageable, accountId);
    }

    public PostDetailResponse getPost(Long postId, Long accountId) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new CustomException(BoardErrorCode.POST_NOT_FOUND));

        long views = viewCountService.getViewCount(postId);
        LikeResponse likeInfo = postLikeService.getLikeInfo(postId, accountId);
        int commentCount = commentService.getCommentCount(postId);
        return PostDetailResponse.from(post, likeInfo.isLiked(), likeInfo.likeCount(), commentCount, views);
    }

    public PostDetailResponse readPost(Long postId, Long accountId) {
        if (accountId != null) {
            viewCountService.incrementIfNew(postId, accountId);
        }
        return getPost(postId, accountId);
    }

    @Transactional
    public LikeResponse likePost(Long postId, Long accountId) {
        if (!postRepository.existsById(postId)) {
            throw new CustomException(BoardErrorCode.POST_NOT_FOUND);
        }

        likeRequestGuard.guardPostLike(postId, accountId);
        return postLikeService.like(postId, accountId);
    }

    @Transactional
    public LikeResponse unlikePost(Long postId, Long accountId) {
        if (!postRepository.existsById(postId)) {
            throw new CustomException(BoardErrorCode.POST_NOT_FOUND);
        }

        likeRequestGuard.guardPostUnlike(postId, accountId);
        return postLikeService.unlike(postId, accountId);
    }

    @Transactional
    public PostSummaryResponse updatePost(Long postId, String title, String content, List<Long> fileIds) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new CustomException(BoardErrorCode.POST_NOT_FOUND));

        post.update(title, content);

        List<PostFile> existingFiles = fileRepository.findAllByPost(post);
        existingFiles.forEach(PostFile::unassignPost);

        linkFiles(post, fileIds);

        return PostSummaryResponse.from(post);
    }

    @Transactional
    public void deletePost(Long postId) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new CustomException(BoardErrorCode.POST_NOT_FOUND));

        List<PostFile> files = fileRepository.findAllByPost(post);
        files.forEach(PostFile::unassignPost);

        viewCountService.deleteViewCount(postId);

        postRepository.delete(post);
    }

    public boolean isOwner(Long postId, Long accountId) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new CustomException(BoardErrorCode.POST_NOT_FOUND));

        return accountId != null && accountId.equals(post.getAccountId());
    }

    private void linkFiles(Post post, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return;
        }
        List<PostFile> files = fileRepository.findAllByIdIn(fileIds);
        files.forEach(file -> file.assignPost(post));
    }

    private Page<PostDetailResponse> toDetailPage(Page<Post> posts, Pageable pageable, Long accountId) {
        List<Post> content = posts.getContent();
        if (content.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, posts.getTotalElements());
        }

        List<Long> postIds = content.stream().map(Post::getId).toList();

        Set<Long> likedPostIds = postLikeService.getLikedPostIds(postIds, accountId);
        Map<Long, Long> viewCounts = viewCountService.getViewCounts(postIds);
        Map<Long, Long> likeCounts = postLikeService.getLikeCounts(postIds);
        Map<Long, Integer> commentCounts = commentService.getCommentCounts(postIds);

        List<PostDetailResponse> responses = content.stream()
            .map(post -> PostDetailResponse.from(
                post,
                likedPostIds.contains(post.getId()),
                likeCounts.getOrDefault(post.getId(), 0L),
                commentCounts.getOrDefault(post.getId(), 0),
                viewCounts.getOrDefault(post.getId(), 0L)
            ))
            .toList();

        return new PageImpl<>(responses, pageable, posts.getTotalElements());
    }

}
