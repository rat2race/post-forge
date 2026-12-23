package dev.iamrat.auth.oauth.infrastructure.external;

import dev.iamrat.auth.oauth.application.OAuth2UserProfile;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;

public record KakaoUserInfo(
    Map<String, Object> attributes,
    Map<String, Object> kakaoAccount
) implements OAuth2UserProfile {

    public KakaoUserInfo {
        if (attributes == null) {
            attributes = Collections.emptyMap();
        }
    }

    @SuppressWarnings("unchecked")
    public KakaoUserInfo(Map<String, Object> attributes) {
        this(
            attributes,
            extractKakaoAccount(attributes)
        );
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractKakaoAccount(Map<String, Object> attributes) {
        if (attributes == null) {
            return Collections.emptyMap();
        }
        Object account = attributes.get("kakao_account");
        return account instanceof Map<?, ?>
            ? (Map<String, Object>) account
            : Collections.emptyMap();
    }

    @Override
    public String getId() {
        return Objects.toString(attributes.get("id"), null);
    }

    @Override
    public String getEmail() {
        return Objects.toString(kakaoAccount.get("email"), null);
    }
}
