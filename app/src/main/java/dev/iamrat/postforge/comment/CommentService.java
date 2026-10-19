package dev.iamrat.postforge.comment;

import dev.iamrat.postforge.auth.AccountService;
import dev.iamrat.postforge.common.BusinessException;
import dev.iamrat.postforge.common.ErrorCode;
import dev.iamrat.postforge.common.PageResponse;
import dev.iamrat.postforge.like.LikeService;
import dev.iamrat.postforge.post.PostRepository;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final AccountService accountService;
    private final LikeService likeService;

    @Transactional
    public CommentResponse create(Long postId, Long accountId, Long parentId, String content) {
        if (!postRepository.existsById(postId)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        if (parentId != null) {
            validateParent(postId, parentId);
        }
        String nickname = accountService.getNickname(accountId);
        Comment comment = commentRepository.save(new Comment(postId, parentId, accountId, nickname, content));
        return CommentResponse.of(comment, false);
    }

    // 없는 글이면 빈 페이지다. 글 존재 확인 쿼리를 따로 보내지 않는다. 좋아요 여부는 한 쪽 분량을 한 번에 묻는다.
    public PageResponse<CommentResponse> list(Long postId, Long accountId, int page, int size) {
        Page<Comment> comments = commentRepository.findByPostId(
            postId, PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt")));
        List<Long> commentIds = comments.getContent().stream().map(Comment::getId).toList();
        Set<Long> liked = likeService.likedCommentIds(commentIds, accountId);
        return PageResponse.from(comments.map(comment -> CommentResponse.of(comment, liked.contains(comment.getId()))));
    }

    @Transactional
    public CommentResponse update(Long postId, Long commentId, Long accountId, String content) {
        Comment comment = getOwnedComment(postId, commentId, accountId);
        comment.update(content);
        commentRepository.flush();
        boolean isLiked = likeService.likedCommentIds(List.of(commentId), accountId).contains(commentId);
        return CommentResponse.of(comment, isLiked);
    }

    // 답글과 좋아요는 FK ON DELETE CASCADE로 DB가 함께 지운다.
    @Transactional
    public void delete(Long postId, Long commentId, Long accountId) {
        commentRepository.delete(getOwnedComment(postId, commentId, accountId));
    }

    private Comment getOwnedComment(Long postId, Long commentId, Long accountId) {
        Comment comment = commentRepository.findById(commentId)
            .filter(found -> found.getPostId().equals(postId))
            .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        if (!comment.isWrittenBy(accountId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return comment;
    }

    private void validateParent(Long postId, Long parentId) {
        Comment parent = commentRepository.findById(parentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        if (!parent.getPostId().equals(postId)) {
            throw new BusinessException(ErrorCode.INVALID_COMMENT_PARENT);
        }
        if (parent.isReply()) {
            throw new BusinessException(ErrorCode.REPLY_DEPTH_EXCEEDED);
        }
    }
}
