package dev.iamrat.board.profile.application;

import dev.iamrat.board.comment.domain.CommentRepository;
import dev.iamrat.board.post.domain.PostRepository;
import dev.iamrat.core.account.NicknameChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class NicknameCopyUpdater {
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;

    // 닉네임 변경과 같은 트랜잭션에서 돈다. 복사본을 고치지 못하면 닉네임 변경도 되돌린다.
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void on(NicknameChanged event) {
        postRepository.updateNickname(event.accountId(), event.nickname());
        commentRepository.updateNickname(event.accountId(), event.nickname());
    }
}
