package dev.iamrat.postforge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API 테스트가 함께 쓰는 요청 묶음. 테스트끼리 DB를 함께 쓰므로 계정은 호출마다 새 이름으로 만든다. */
public class TestApi {

    public static final String PASSWORD = "Passw0rd!";
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MockMvc mockMvc;

    public TestApi(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    /** 아이디는 영문·숫자 4-20자다. 실행마다, 호출마다 달라야 한다. */
    public static String uniqueName() {
        return "u" + Long.toString(System.nanoTime(), 36) + SEQ.incrementAndGet();
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }

    /** json("title", "제목", "parentId", null) 처럼 키와 값을 번갈아 받는다. null 값도 그대로 싣는다. */
    public static String json(Object... keyValues) {
        Map<Object, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        try {
            return MAPPER.writeValueAsString(map);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static Object read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    public ResultActions register(String username, String nickname) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json("username", username, "password", PASSWORD, "nickname", nickname)));
    }

    public String login(String username, String password) throws Exception {
        ResultActions result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("username", username, "password", password)))
            .andExpect(status().isOk());
        return (String) read(result, "$.accessToken");
    }

    /** 새 계정으로 가입하고 access token을 돌려준다. */
    public String signUpAndLogin() throws Exception {
        String name = uniqueName();
        register(name, name).andExpect(status().isCreated());
        return login(name, PASSWORD);
    }

    public long createPost(String token) throws Exception {
        return createPost(token, "테스트 제목", "테스트 본문입니다. 열 글자를 넘깁니다.");
    }

    public long createPost(String token, String title, String content) throws Exception {
        ResultActions result = mockMvc.perform(post("/api/posts")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("title", title, "content", content)))
            .andExpect(status().isCreated());
        return ((Number) read(result, "$.id")).longValue();
    }

    public ResultActions createComment(String token, long postId, Long parentId) throws Exception {
        return mockMvc.perform(post("/api/posts/{postId}/comments", postId)
            .header(HttpHeaders.AUTHORIZATION, bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(json("parentId", parentId, "content", "테스트 댓글")));
    }

    public long createCommentId(String token, long postId, Long parentId) throws Exception {
        ResultActions result = createComment(token, postId, parentId).andExpect(status().isCreated());
        return ((Number) read(result, "$.id")).longValue();
    }
}
