package dev.iamrat.board.like.comment.service;

import dev.iamrat.board.comment.repository.CommentRepository;
import dev.iamrat.board.like.dto.LikeResponse;
import dev.iamrat.board.like.comment.entity.CommentLike;
import dev.iamrat.board.like.comment.repository.CommentLikeRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import dev.iamrat.board.like.service.AbstractLikeService;

@Service
@RequiredArgsConstructor
public class CommentLikeService extends AbstractLikeService {
    private final CommentLikeRepository commentLikeRepository;
    private final CommentRepository commentRepository;

    @Transactional
    public LikeResponse like(Long commentId, Long accountId) {
        return likeTarget(commentId, accountId);
    }

    @Transactional
    public LikeResponse unlike(Long commentId, Long accountId) {
        return unlikeTarget(commentId, accountId);
    }

    public Map<Long, Long> getLikeCounts(List<Long> commentIds) {
        return getLikeCountMap(commentIds);
    }

    public Set<Long> getLikedCommentIds(List<Long> commentIds, Long accountId) {
        return getLikedTargetIds(commentIds, accountId);
    }

    @Override
    protected boolean existsByTargetIdAndAccountId(Long targetId, Long accountId) {
        return commentLikeRepository.existsByComment_IdAndAccountId(targetId, accountId);
    }

    @Override
    protected void saveLike(Long targetId, Long accountId) {
        commentLikeRepository.save(CommentLike.of(commentRepository.getReferenceById(targetId), accountId));
    }

    @Override
    protected long countByTargetId(Long targetId) {
        return commentLikeRepository.countByComment_Id(targetId);
    }

    @Override
    protected void updateLikeCount(Long targetId, long likeCount) {
        commentRepository.updateLikeCount(targetId, likeCount);
    }

    @Override
    protected void deleteByTargetIdAndAccountId(Long targetId, Long accountId) {
        commentLikeRepository.deleteByComment_IdAndAccountId(targetId, accountId);
    }

    @Override
    protected List<Object[]> countByTargetIds(List<Long> targetIds) {
        return commentLikeRepository.countByCommentIds(targetIds);
    }

    @Override
    protected Set<Long> findLikedTargetIds(Long accountId, List<Long> targetIds) {
        return commentLikeRepository.findLikedCommentIdsByAccountIdAndCommentIds(accountId, targetIds);
    }
}
