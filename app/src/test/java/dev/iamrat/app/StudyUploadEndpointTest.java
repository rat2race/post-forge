package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.auth.account.application.AccountCommandService;
import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.auth.security.infrastructure.principal.AccountAuthorityMapper;
import dev.iamrat.auth.token.application.TokenIssuer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** 실제 보안·예외 처리 구성으로 파일 업로드 엔드포인트를 부른다. */
@Tag("integration")
@Testcontainers
@SpringBootTest(properties = {
    "spring.config.import=optional:classpath:application-monitoring.yml",
    // 업로드 뒤 비동기 문제 생성이 로컬 LLM에 닿지 않게 닫힌 포트를 준다.
    "LLM_CHAT_BASE_URL=http://127.0.0.1:9"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudyUploadEndpointTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private AccountCommandService accountCommandService;
    @Autowired private TokenIssuer tokenIssuer;
    @Autowired private ObjectMapper objectMapper;

    private String bearer;

    @BeforeEach
    void signIn() {
        String suffix = Long.toString(System.nanoTime(), 36);
        Account account = accountCommandService.createGeneralAccount(
            "up" + suffix, "Upload1234!", "up" + suffix + "@test.local", "업" + suffix.substring(0, 6));
        bearer = "Bearer " + tokenIssuer.generateAccessToken(account.getId(), AccountAuthorityMapper.toAuthorityNames(account));
    }

    @Test
    @DisplayName("마크다운 파일을 올리면 201과 함께 그 글자로 문서가 생긴다")
    void uploadsMarkdownFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "격리 수준.md", "text/markdown",
            "READ COMMITTED는 커밋된 데이터만 읽는다.".getBytes(StandardCharsets.UTF_8));

        MvcResult created = mockMvc.perform(multipart("/api/study/sources/files").file(file).header(AUTHORIZATION, bearer))
            .andReturn();
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        JsonNode detail = objectMapper.readTree(mockMvc.perform(get("/api/study/sources/{id}", id).header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getContentAsString());
        assertThat(detail.get("title").asText()).isEqualTo("격리 수준");
    }

    @Test
    @DisplayName("모르는 형식은 400, 20MB를 넘으면 413이다")
    void rejectsUnsupportedAndLargeFiles() throws Exception {
        MockMultipartFile slides = new MockMultipartFile("file", "slides.pptx", "application/octet-stream", new byte[] {1, 2, 3});
        MockMultipartFile big = new MockMultipartFile("file", "big.txt", "text/plain", new byte[20 * 1024 * 1024 + 1]);

        assertThat(mockMvc.perform(multipart("/api/study/sources/files").file(slides).header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(mockMvc.perform(multipart("/api/study/sources/files").file(big).header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getStatus()).isEqualTo(413);
    }

    @Test
    @DisplayName("파일 없이 보내면 400이다")
    void rejectsMissingFilePart() throws Exception {
        assertThat(mockMvc.perform(multipart("/api/study/sources/files").header(AUTHORIZATION, bearer))
            .andReturn().getResponse().getStatus()).isEqualTo(400);
    }
}
