package dev.iamrat.app.config.openapi;

import java.util.Arrays;
import java.util.stream.Stream;

final class PostForgeOpenApiRoutes {
    static final String[] AUTH = {
            "/api/auth/**",
            "/api/user/account",
            "/api/user/account/**",
            "/api/admin/accounts/**"
    };
    static final String[] BOARD = {
            "/api/posts/**",
            "/api/user/profile",
            "/api/user/profile/**"
    };
    static final String[] ALL = Stream.of(AUTH, BOARD)
            .flatMap(Arrays::stream)
            .toArray(String[]::new);

    private PostForgeOpenApiRoutes() {
    }
}
