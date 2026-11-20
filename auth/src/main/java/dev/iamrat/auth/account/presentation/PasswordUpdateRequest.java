package dev.iamrat.auth.account.presentation;

import dev.iamrat.core.account.PasswordRule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordUpdateRequest(
    @NotBlank(message = "현재 비밀번호를 입력해주세요")
    String currentPassword,

    @NotBlank(message = "새 비밀번호를 입력해주세요")
    @Size(min = PasswordRule.MIN_LENGTH, max = PasswordRule.MAX_LENGTH, message = PasswordRule.LENGTH_MESSAGE)
    @Pattern(regexp = PasswordRule.PATTERN, message = PasswordRule.PATTERN_MESSAGE)
    String newPassword
) {
}
