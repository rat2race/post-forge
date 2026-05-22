package dev.iamrat.board.like.post.service;

import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.board.like.dto.LikeResponse;
import dev.iamrat.board.like.post.entity.PostLike;
import dev.iamrat.board.like.post.repository.PostLikeRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import dev.iamrat.board.like.service.AbstractLikeService;
import dev.iamrat.board.post.repository.PostRepository;

@Service
@RequiredArgsConstructor
public class PostLikeService extends AbstractLikeService {
    private final PostLikeRepository postLikeRepository;
    private final PostRepository postRepository;

    @Transactional
    public LikeResponse like(Long postId, Long accountId) {
        return likeTarget(postId, accountId);
    }

    @Transactional
    public LikeResponse unlike(Long postId, Long accountId) {
        return unlikeTarget(postId, accountId);
    }

    public LikeResponse getLikeInfo(Long postId, Long accountId) {
        if (postId == null) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }

        long likeCount = postLikeRepository.countByPost_Id(postId);
        boolean liked = accountId != null && postLikeRepository.existsByPost_IdAndAccountId(postId, accountId);

        return new LikeResponse(liked, likeCount);
    }

    public Map<Long, Long> getLikeCounts(List<Long> postIds) {
        return getLikeCountMap(postIds);
    }

    public Set<Long> getLikedPostIds(List<Long> postIds, Long accountId) {
        return getLikedTargetIds(postIds, accountId);
    }

    @Override
    protected boolean existsByTargetIdAndAccountId(Long targetId, Long accountId) {
        return postLikeRepository.existsByPost_IdAndAccountId(targetId, accountId);
    }

    @Override
    protected void saveLike(Long targetId, Long accountId) {
        postLikeRepository.save(PostLike.of(postRepository.getReferenceById(targetId), accountId));
    }

    @Override
    protected long countByTargetId(Long targetId) {
        return postLikeRepository.countByPost_Id(targetId);
    }

    @Override
    protected void updateLikeCount(Long targetId, long likeCount) {
        postRepository.updateLikeCount(targetId, likeCount);
    }

    @Override
    protected void deleteByTargetIdAndAccountId(Long targetId, Long accountId) {
        postLikeRepository.deleteByPost_IdAndAccountId(targetId, accountId);
    }

    @Override
    protected List<Object[]> countByTargetIds(List<Long> targetIds) {
        return postLikeRepository.countByPostIds(targetIds);
    }

    @Override
    protected Set<Long> findLikedTargetIds(Long accountId, List<Long> targetIds) {
        return postLikeRepository.findLikedPostIdsByAccountIdAndPostIds(accountId, targetIds);
    }
}
