package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.iamrat.board.view.application.ViewCountSyncScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class BoardSmokeTest extends SmokeTestSupport {

    private static final String POST_JSON = """
        {"title":"스모크 글","content":"게시판 스모크 테스트 본문입니다","tags":["smoke"]}""";

    private static final String COMMENT_JSON = """
        {"content":"스모크 댓글입니다"}""";

    @Autowired
    private ViewCountSyncScheduler viewCountSyncScheduler;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("글을 쓰고 찾고 고치고 지운다")
    void postLifecycle() throws Exception {
        String bearer = bearer(account("postwriter"));
        long postId = createdId(post("/api/posts"), bearer, """
            {"title":"검색될 제목","content":"게시판 스모크 테스트 본문입니다","tags":["smoke"]}""");

        mockMvc.perform(get("/api/posts").param("keyword", "검색될 제목"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(postId));

        mockMvc.perform(put("/api/posts/{postId}", postId).header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"title":"고친 제목","content":"고친 본문도 열 글자를 넘깁니다","tags":["edited"]}"""))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/{postId}", postId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("고친 제목"))
            .andExpect(jsonPath("$.tags[0]").value("edited"));

        mockMvc.perform(delete("/api/posts/{postId}", postId).header(AUTHORIZATION, bearer))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/posts/{postId}", postId))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("남의 글은 고치지 못한다")
    void othersPostIsForbidden() throws Exception {
        long postId = createdId(post("/api/posts"), bearer(account("postowner")), POST_JSON);

        mockMvc.perform(put("/api/posts/{postId}", postId).header(AUTHORIZATION, bearer(account("postintruder")))
                .contentType(APPLICATION_JSON).content(POST_JSON))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("글 좋아요를 눌렀다가 취소한다")
    void likesPost() throws Exception {
        String bearer = bearer(account("postliker"));
        long postId = createdId(post("/api/posts"), bearer, POST_JSON);

        mockMvc.perform(post("/api/posts/{postId}/like", postId).header(AUTHORIZATION, bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isLiked").value(true))
            .andExpect(jsonPath("$.likeCount").value(1));

        mockMvc.perform(delete("/api/posts/{postId}/like", postId).header(AUTHORIZATION, bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isLiked").value(false))
            .andExpect(jsonPath("$.likeCount").value(0));
    }

    @Test
    @DisplayName("글을 읽으면 계정당 한 번만 조회수가 오르고 동기화하면 DB에 남는다")
    void viewCountReachesDatabase() throws Exception {
        long postId = createdId(post("/api/posts"), bearer(account("viewwriter")), POST_JSON);
        String reader = bearer(account("viewreader"));

        for (int read = 0; read < 2; read++) {
            mockMvc.perform(get("/api/posts/{postId}", postId).header(AUTHORIZATION, reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.views").value(1));
        }

        viewCountSyncScheduler.syncViewCountsToDb();

        assertThat(jdbcTemplate.queryForObject("select views from posts where id = ?", Long.class, postId)).isEqualTo(1L);
    }

    @Test
    @DisplayName("댓글과 답글을 쓰고 고치고 지운다")
    void commentLifecycle() throws Exception {
        String bearer = bearer(account("commentwriter"));
        long postId = createdId(post("/api/posts"), bearer, POST_JSON);
        long commentId = createdId(post("/api/posts/{postId}/comments", postId), bearer, COMMENT_JSON);
        long replyId = createdId(post("/api/posts/{postId}/comments", postId), bearer, """
            {"parentId":%d,"content":"스모크 답글입니다"}""".formatted(commentId));

        mockMvc.perform(get("/api/posts/{postId}/comments", postId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].replyCount").value(1))
            .andExpect(jsonPath("$.content[1].parentId").value(commentId));

        mockMvc.perform(put("/api/posts/{postId}/comments/{commentId}", postId, replyId)
                .header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"content":"고친 답글입니다"}"""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").value("고친 답글입니다"));

        mockMvc.perform(delete("/api/posts/{postId}/comments/{commentId}", postId, replyId).header(AUTHORIZATION, bearer))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/posts/{postId}/comments", postId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("댓글 좋아요를 눌렀다가 취소한다")
    void likesComment() throws Exception {
        String bearer = bearer(account("commentliker"));
        long postId = createdId(post("/api/posts"), bearer, POST_JSON);
        long commentId = createdId(post("/api/posts/{postId}/comments", postId), bearer, COMMENT_JSON);

        mockMvc.perform(post("/api/posts/{postId}/comments/{commentId}/like", postId, commentId).header(AUTHORIZATION, bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isLiked").value(true))
            .andExpect(jsonPath("$.likeCount").value(1));

        mockMvc.perform(delete("/api/posts/{postId}/comments/{commentId}/like", postId, commentId).header(AUTHORIZATION, bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isLiked").value(false))
            .andExpect(jsonPath("$.likeCount").value(0));
    }

    @Test
    @DisplayName("프로필 경로로 닉네임과 비밀번호를 바꾼다")
    void updatesProfile() throws Exception {
        String bearer = bearer(account("profileuser"));

        mockMvc.perform(patch("/api/user/profile/nickname").header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"nickname":"바뀐프로필"}"""))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/user/profile").header(AUTHORIZATION, bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nickname").value("바뀐프로필"));

        mockMvc.perform(patch("/api/user/profile/password").header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"currentPassword":"%s","newPassword":"Changed1234!"}""".formatted(PASSWORD)))
            .andExpect(status().isNoContent());
        login("profileuser", "Changed1234!");
    }
}
