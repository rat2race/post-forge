package dev.iamrat.auth.oauth.infrastructure.external;

import dev.iamrat.auth.oauth.application.OAuth2UserProfile;
import java.util.Map;
import java.util.Objects;

public record GoogleUserInfo(
    Map<String, Object> attributes
) implements OAuth2UserProfile {

    @Override
    public String getId() {
        return Objects.toString(attributes.get("sub"), null);
    }

    @Override
    public String getEmail() {
        return Objects.toString(attributes.get("email"), null);
    }
}
