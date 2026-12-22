package dev.iamrat.app;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.iamrat.auth.account.application.AccountCommandService;
import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.auth.security.infrastructure.principal.AccountAuthorityMapper;
import dev.iamrat.auth.token.application.TokenIssuer;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.ObjectMapper;

@Tag("integration")
@SpringBootTest(properties = "spring.config.import=optional:classpath:application-monitoring.yml")
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class SmokeTestSupport {

    protected static final String PASSWORD = "Smoke1234!";

    protected static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.31.2").withExposedPorts(1025, 8025);

    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        REDIS.start();
        MAILPIT.start();
    }

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.mail.host", MAILPIT::getHost);
        registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected AccountCommandService accountCommandService;

    @Autowired
    private TokenIssuer tokenIssuer;

    protected Account account(String username) {
        return accountCommandService.createGeneralAccount(username, PASSWORD, username + "@test.local", username);
    }

    protected String bearer(Account account) {
        return "Bearer " + tokenIssuer.generateAccessToken(account.getId(), AccountAuthorityMapper.toAuthorityNames(account));
    }

    protected MvcResult login(String username, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("""
                {"username":"%s","password":"%s"}""".formatted(username, password)))
            .andExpect(status().isOk())
            .andReturn();
    }

    protected long createdId(MockHttpServletRequestBuilder request, String bearer, String json) throws Exception {
        String body = mockMvc.perform(request.header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content(json))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }
}
