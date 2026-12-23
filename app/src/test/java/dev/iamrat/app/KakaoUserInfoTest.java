package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.auth.oauth.infrastructure.external.KakaoUserInfo;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class KakaoUserInfoTest {

    @Test
    @DisplayName("카카오 응답에서 id와 kakao_account의 이메일을 꺼낸다")
    void readsIdAndEmail() {
        KakaoUserInfo userInfo = new KakaoUserInfo(Map.of(
            "id", 12345L,
            "kakao_account", Map.of("email", "kakao@example.com")
        ));

        assertThat(userInfo.getId()).isEqualTo("12345");
        assertThat(userInfo.getEmail()).isEqualTo("kakao@example.com");
    }

    @Test
    @DisplayName("kakao_account가 없으면 이메일은 null이다")
    void missingAccountHasNoEmail() {
        KakaoUserInfo userInfo = new KakaoUserInfo(Map.of("id", 12345L));

        assertThat(userInfo.getId()).isEqualTo("12345");
        assertThat(userInfo.getEmail()).isNull();
    }

    @Test
    @DisplayName("kakao_account가 객체가 아니면 이메일은 null이다")
    void nonObjectAccountHasNoEmail() {
        KakaoUserInfo userInfo = new KakaoUserInfo(Map.of("id", 12345L, "kakao_account", "invalid-account"));

        assertThat(userInfo.getId()).isEqualTo("12345");
        assertThat(userInfo.getEmail()).isNull();
    }

    @Test
    @DisplayName("응답이 null이면 id와 이메일은 null이다")
    void nullAttributesHasNoFields() {
        KakaoUserInfo userInfo = new KakaoUserInfo((Map<String, Object>) null);

        assertThat(userInfo.getId()).isNull();
        assertThat(userInfo.getEmail()).isNull();
    }
}
