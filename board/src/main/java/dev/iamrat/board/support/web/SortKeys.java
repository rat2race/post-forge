package dev.iamrat.board.support.web;

import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import java.util.Set;
import org.springframework.data.domain.Pageable;

public final class SortKeys {

    private SortKeys() {
    }

    public static void require(Pageable pageable, Set<String> allowed) {
        boolean unknown = pageable.getSort().stream().anyMatch(order -> !allowed.contains(order.getProperty()));
        if (unknown) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }
    }
}
