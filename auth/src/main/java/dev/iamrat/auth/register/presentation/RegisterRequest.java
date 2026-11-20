package dev.iamrat.auth.register.presentation;

import dev.iamrat.auth.register.application.RegisterCommand;
import dev.iamrat.core.account.PasswordRule;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank(message = "아이디는 필수입니다")
    @Size(min = 4, max = 20, message = "아이디는 4-20자여야 합니다")
    @Pattern(regexp = "^[a-zA-Z0-9]+$", message = "아이디는 영문자와 숫자만 가능합니다")
    String username,

    @NotBlank(message = "비밀번호는 필수입니다")
    @Size(min = PasswordRule.MIN_LENGTH, max = PasswordRule.MAX_LENGTH, message = PasswordRule.LENGTH_MESSAGE)
    @Pattern(regexp = PasswordRule.PATTERN, message = PasswordRule.PATTERN_MESSAGE)
    String password,

    @NotBlank(message = "이메일은 필수입니다")
    @Email(message = "올바른 이메일 형식이 아닙니다")
    String email,

    @NotBlank(message = "닉네임은 필수입니다")
    @Size(min = 2, max = 20, message = "닉네임은 2-20자여야 합니다")
    @Pattern(regexp = "^[가-힣a-zA-Z0-9_]+$", message = "닉네임은 한글, 영문, 숫자, 언더스코어만 가능합니다")
    String nickname
) {
    public RegisterCommand toCommand() {
        return new RegisterCommand(username, password, email, nickname);
    }
}
