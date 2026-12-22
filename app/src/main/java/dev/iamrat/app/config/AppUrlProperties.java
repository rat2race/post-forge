package dev.iamrat.app.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@Component
@ConfigurationProperties(prefix = "app.url")
public class AppUrlProperties {

    private static final String URL_PATTERN = "^https?://.*[^/]$";
    private static final String URL_MESSAGE = "http(s):// 로 시작하고 끝에 /가 없어야 합니다";

    @NotBlank(message = "APP_FRONTEND_BASE_URL이 필요합니다")
    @Pattern(regexp = URL_PATTERN, message = URL_MESSAGE)
    private String frontend;

    @NotBlank(message = "APP_API_BASE_URL이 필요합니다")
    @Pattern(regexp = URL_PATTERN, message = URL_MESSAGE)
    private String api;
}
