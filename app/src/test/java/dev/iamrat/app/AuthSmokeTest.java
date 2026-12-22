package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.LOCATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.auth.oauth.application.OAuth2CodeService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

class AuthSmokeTest extends SmokeTestSupport {

    @Autowired
    private OAuth2CodeService oAuth2CodeService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("메일 링크로 인증하고 가입한 뒤 로그인한다")
    void signUpWithEmailVerification() throws Exception {
        String email = "signup@test.local";
        mockMvc.perform(post("/api/auth/email/send").contentType(APPLICATION_JSON).content("""
                {"email":"%s"}""".formatted(email)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/email/verify").param("token", mailedToken(email)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content("""
                {"username":"signupuser","password":"%s","email":"%s","nickname":"가입자"}""".formatted(PASSWORD, email)))
            .andExpect(status().isCreated());

        login("signupuser", PASSWORD);
    }

    @Test
    @DisplayName("재발급한 토큰은 쓸 수 있고 옛 refresh token은 막힌다")
    void reissueRotatesRefreshToken() throws Exception {
        account("rotateuser");
        Cookie oldCookie = refreshCookie(login("rotateuser", PASSWORD));

        Thread.sleep(1_100);
        MvcResult reissued = mockMvc.perform(post("/api/auth/token/reissue").cookie(oldCookie))
            .andExpect(status().isOk())
            .andReturn();

        mockMvc.perform(get("/api/user/account").header(AUTHORIZATION, bearerOf(reissued)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("rotateuser"));
        mockMvc.perform(post("/api/auth/token/reissue").cookie(oldCookie))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("로그아웃하면 재발급이 막힌다")
    void logoutRevokesRefreshToken() throws Exception {
        account("logoutuser");
        MvcResult login = login("logoutuser", PASSWORD);

        mockMvc.perform(post("/api/auth/logout").header(AUTHORIZATION, bearerOf(login)))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/token/reissue").cookie(refreshCookie(login)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("소셜 로그인을 시작하면 제공자 로그인 화면으로 보낸다")
    void socialLoginStartsAtProvider() throws Exception {
        for (String provider : List.of("google", "naver", "kakao")) {
            mockMvc.perform(get("/oauth2/authorization/{provider}", provider))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(LOCATION, containsString("client_id=dummy-" + provider + "-client-id")));
        }
    }

    @Test
    @DisplayName("소셜 로그인 코드는 한 번만 토큰으로 바꾼다")
    void socialCodeExchangesOnce() throws Exception {
        Account account = accountCommandService.createOAuthAccount("KAKAO", "smoke", "social@test.local", "소셜계정");
        String json = """
            {"code":"%s"}""".formatted(oAuth2CodeService.createCode(account.getId()));

        MvcResult exchanged = mockMvc.perform(post("/api/auth/oauth2/exchange").contentType(APPLICATION_JSON).content(json))
            .andExpect(status().isOk())
            .andReturn();

        assertThat(refreshCookie(exchanged)).isNotNull();
        mockMvc.perform(get("/api/user/account").header(AUTHORIZATION, bearerOf(exchanged)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isOAuthUser").value(true));
        mockMvc.perform(post("/api/auth/oauth2/exchange").contentType(APPLICATION_JSON).content(json))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("계정 경로로 닉네임과 비밀번호를 바꾼다")
    void updatesAccount() throws Exception {
        String bearer = bearer(account("accountuser"));

        mockMvc.perform(patch("/api/user/account/nickname").header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"nickname":"바뀐계정"}"""))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/user/account").header(AUTHORIZATION, bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nickname").value("바뀐계정"));

        mockMvc.perform(patch("/api/user/account/password").header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"currentPassword":"%s","newPassword":"Changed1234!"}""".formatted(PASSWORD)))
            .andExpect(status().isNoContent());
        login("accountuser", "Changed1234!");
    }

    @Test
    @DisplayName("관리자는 다른 계정에 관리자 권한을 준다")
    void adminGrantsAdminRole() throws Exception {
        Account admin = account("adminactor");
        Account target = account("admintarget");
        String grant = "/api/admin/accounts/{accountId}/roles/admin";

        mockMvc.perform(put(grant, target.getId()).header(AUTHORIZATION, bearer(admin)))
            .andExpect(status().isForbidden());

        jdbcTemplate.update("insert into account_roles (account_id, role) values (?, 'ADMIN')", admin.getId());
        mockMvc.perform(put(grant, target.getId()).header(AUTHORIZATION, bearerOf(login("adminactor", PASSWORD))))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/user/account").header(AUTHORIZATION, bearer(target)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.roles", hasItem("ROLE_ADMIN")));
    }

    @Test
    @DisplayName("계정을 정지하면 토큰·재발급·로그인이 막히고 풀면 다시 쓸 수 있다")
    void adminSuspendsAndRestoresAccount() throws Exception {
        Account admin = account("suspendactor");
        Account target = account("suspendtarget");
        jdbcTemplate.update("insert into account_roles (account_id, role) values (?, 'ADMIN')", admin.getId());
        String adminBearer = bearerOf(login("suspendactor", PASSWORD));
        MvcResult targetLogin = login("suspendtarget", PASSWORD);
        String targetBearer = bearerOf(targetLogin);

        updateStatus(adminBearer, target, "SUSPENDED").andExpect(status().isNoContent());

        mockMvc.perform(get("/api/user/account").header(AUTHORIZATION, targetBearer))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        mockMvc.perform(post("/api/auth/token/reissue").cookie(refreshCookie(targetLogin)))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("""
                {"username":"suspendtarget","password":"%s"}""".formatted(PASSWORD)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("ACCOUNT_NOT_ACTIVE"));

        updateStatus(adminBearer, target, "ACTIVE").andExpect(status().isNoContent());

        mockMvc.perform(get("/api/user/account").header(AUTHORIZATION, targetBearer))
            .andExpect(status().isOk());
        login("suspendtarget", PASSWORD);
    }

    @Test
    @DisplayName("관리자가 아니면 계정을 정지하지 못한다")
    void nonAdminCannotSuspendAccount() throws Exception {
        Account target = account("keptactive");

        updateStatus(bearer(account("notadmin")), target, "SUSPENDED").andExpect(status().isForbidden());

        login("keptactive", PASSWORD);
    }

    private ResultActions updateStatus(String bearer, Account target, String accountStatus) throws Exception {
        return mockMvc.perform(put("/api/admin/accounts/{accountId}/status", target.getId())
            .header(AUTHORIZATION, bearer).contentType(APPLICATION_JSON).content("""
                {"status":"%s"}""".formatted(accountStatus)));
    }

    private String mailedToken(String email) {
        RestClient mailpit = RestClient.create("http://%s:%d/api/v1".formatted(MAILPIT.getHost(), MAILPIT.getMappedPort(8025)));
        JsonNode found = mailpit.get().uri("/search?query={query}", "to:\"" + email + "\"").retrieve().body(JsonNode.class);
        JsonNode message = mailpit.get().uri("/message/{id}", found.get("messages").get(0).get("ID").asString()).retrieve().body(JsonNode.class);
        Matcher link = Pattern.compile("/email/verify\\?token=([0-9a-f-]+)").matcher(message.get("HTML").asString());
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    private String bearerOf(MvcResult tokenResponse) throws Exception {
        return "Bearer " + objectMapper.readTree(tokenResponse.getResponse().getContentAsString()).get("accessToken").asString();
    }

    private static Cookie refreshCookie(MvcResult tokenResponse) {
        return tokenResponse.getResponse().getCookie("refresh_token");
    }
}
