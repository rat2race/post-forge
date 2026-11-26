package dev.iamrat.board.profile.application;

import dev.iamrat.board.comment.domain.CommentRepository;
import dev.iamrat.board.post.domain.PostRepository;
import dev.iamrat.core.account.NicknameChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class NicknameCopyUpdater {
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(
        topics = NicknameChanged.TOPIC,
        groupId = "board-nickname-copy",
        properties = {
            "auto.offset.reset=earliest",
            "key.deserializer=org.apache.kafka.common.serialization.StringDeserializer",
            "value.deserializer=org.apache.kafka.common.serialization.StringDeserializer"
        })
    @Transactional
    public void on(String payload) {
        NicknameChanged event = objectMapper.readValue(payload, NicknameChanged.class);
        postRepository.updateNickname(event.accountId(), event.nickname());
        commentRepository.updateNickname(event.accountId(), event.nickname());
    }
}
