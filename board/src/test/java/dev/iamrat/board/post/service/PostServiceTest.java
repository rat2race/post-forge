package dev.iamrat.board.post.service;

import dev.iamrat.board.comment.service.CommentService;
import dev.iamrat.board.file.repository.FileRepository;
import dev.iamrat.board.like.dto.LikeResponse;
import dev.iamrat.board.like.post.service.PostLikeService;
import dev.iamrat.board.like.support.LikeRequestGuard;
import dev.iamrat.board.post.dto.PostDetailResponse;
import dev.iamrat.board.post.dto.PostSummaryResponse;
import dev.iamrat.board.post.entity.Post;
import dev.iamrat.board.post.repository.PostRepository;
import dev.iamrat.core.account.AccountProfile;
import dev.iamrat.core.account.AccountProfileReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttribute;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostLikeService postLikeService;

    @Mock
    private LikeRequestGuard likeRequestGuard;

    @Mock
    private CommentService commentService;

    @Mock
    private FileRepository fileRepository;

    @Mock
    private ViewCountService viewCountService;

    @Mock
    private AccountProfileReader accountProfileReader;

    @InjectMocks
    private PostService postService;

    @Test
    @DisplayName("게시글 생성 시 principal 값이 아니라 account profile 포트의 닉네임을 저장한다")
    void savePost_usesAccountProfileNickname() {
        given(accountProfileReader.getProfile(1L)).willReturn(new AccountProfile(1L, "포트닉네임"));

        PostSummaryResponse response = postService.savePost(
            "title",
            "content",
            1L,
            List.of()
        );

        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(postRepository).save(postCaptor.capture());
        assertThat(postCaptor.getValue().getNickname()).isEqualTo("포트닉네임");
        assertThat(response.nickname()).isEqualTo("포트닉네임");
    }

    @Test
    @DisplayName("익명 사용자가 게시글을 읽을 때 조회수 증가는 건너뛴다")
    void readPost_whenAnonymous_skipsViewIncrement() {
        Long postId = 1L;
        Post post = Post.builder()
            .id(postId)
            .title("title")
            .content("content")
            .summary("summary")
            .tags(List.of("tag"))
            .accountId(1L)
            .nickname("writer")
            .build();

        given(postRepository.findById(postId)).willReturn(Optional.of(post));
        given(viewCountService.getViewCount(postId)).willReturn(3L);
        given(postLikeService.getLikeInfo(postId, null)).willReturn(new LikeResponse(false, 1L));
        given(commentService.getCommentCount(postId)).willReturn(2);

        PostDetailResponse response = postService.readPost(postId, null);

        assertThat(response.views()).isEqualTo(3L);
        assertThat(response.isLiked()).isFalse();
        verify(viewCountService, never()).incrementIfNew(postId, null);
    }

    @Test
    @DisplayName("게시글 좋아요 요청은 read-only가 아닌 쓰기 트랜잭션을 사용한다")
    void likePost_usesReadWriteTransaction() throws NoSuchMethodException {
        TransactionAttribute transactionAttribute = getTransactionAttribute("likePost");

        assertThat(transactionAttribute).isNotNull();
        assertThat(transactionAttribute.isReadOnly()).isFalse();
    }

    @Test
    @DisplayName("게시글 좋아요 취소 요청은 read-only가 아닌 쓰기 트랜잭션을 사용한다")
    void unlikePost_usesReadWriteTransaction() throws NoSuchMethodException {
        TransactionAttribute transactionAttribute = getTransactionAttribute("unlikePost");

        assertThat(transactionAttribute).isNotNull();
        assertThat(transactionAttribute.isReadOnly()).isFalse();
    }

    private TransactionAttribute getTransactionAttribute(String methodName) throws NoSuchMethodException {
        Method method = PostService.class.getMethod(methodName, Long.class, Long.class);
        return new AnnotationTransactionAttributeSource()
            .getTransactionAttribute(method, PostService.class);
    }
}
