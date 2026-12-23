package dev.iamrat.app.config.openapi;

import static dev.iamrat.app.config.openapi.OpenApiConfig.JWT_SECURITY_SCHEME;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;

@Configuration
public class PostForgeOpenApiGroups {

    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder()
            .group("all")
            .pathsToMatch(PostForgeOpenApiRoutes.ALL)
            .build();
    }

    @Bean
    public GroupedOpenApi authApi() {
        return GroupedOpenApi.builder()
            .group("auth")
            .pathsToMatch(PostForgeOpenApiRoutes.AUTH)
            .build();
    }

    @Bean
    public GroupedOpenApi boardApi() {
        return GroupedOpenApi.builder()
            .group("board")
            .pathsToMatch(PostForgeOpenApiRoutes.BOARD)
            .build();
    }

    @Bean
    public OperationCustomizer securityOperationCustomizer() {
        return (operation, handlerMethod) -> {
            if (hasPreAuthorize(handlerMethod)) {
                addSecurityRequirement(operation, JWT_SECURITY_SCHEME);
            }

            return operation;
        };
    }

    private void addSecurityRequirement(Operation operation, String schemeName) {
        if (operation.getSecurity() != null
            && operation.getSecurity().stream().anyMatch(requirement -> requirement.containsKey(schemeName))) {
            return;
        }
        operation.addSecurityItem(new SecurityRequirement().addList(schemeName));
    }

    private boolean hasPreAuthorize(HandlerMethod handlerMethod) {
        return AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), PreAuthorize.class) != null
            || AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), PreAuthorize.class) != null;
    }
}
