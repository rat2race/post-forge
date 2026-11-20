package dev.iamrat.auth.account.presentation;

import dev.iamrat.auth.account.domain.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record AccountStatusUpdateRequest(
    @NotNull(message = "계정 상태를 입력해주세요")
    AccountStatus status
) {
}
