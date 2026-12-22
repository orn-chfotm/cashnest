package com.cashnest.global.config;

import com.cashnest.global.response.FailResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API 문서의 공통 설정. access_token 쿠키 인증 방식(cookieAuth)을 정의하고,
 * 모든 API에 해당하는 공통 오류 응답(401, 403, 500)을 생성된 문서에 붙인다.
 */
@Configuration
@SecurityScheme(name = "cookieAuth", type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.COOKIE, paramName = "access_token")
public class OpenApiConfig {

    private static final String FAIL_SCHEMA = "FailResponse";

    /** 401은 보안 요구가 있는 API에, 403은 GET이 아닌 API에, 500은 모든 API에 붙인다. 메서드에 선언한 응답은 그대로 둔다. */
    @Bean
    public OpenApiCustomizer commonErrorResponses() {
        return openApi -> {
            openApi.getComponents().getSchemas()
                    .putAll(ModelConverters.getInstance().read(FailResponse.class));
            openApi.getPaths().values().forEach(path -> path.readOperationsMap().forEach((method, operation) -> {
                ApiResponses responses = operation.getResponses();
                if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()) {
                    responses.putIfAbsent("401", fail("`UNAUTHORIZED`: 로그인이 필요하다."));
                }
                if (method != PathItem.HttpMethod.GET) {
                    responses.putIfAbsent("403", fail("`FORBIDDEN`: CSRF token이 없거나 맞지 않는다."));
                }
                responses.putIfAbsent("500", fail("`INTERNAL_ERROR`: 서버 오류가 발생했다."));
            }));
        };
    }

    private ApiResponse fail(String description) {
        Schema<?> schema = new Schema<>().$ref("#/components/schemas/" + FAIL_SCHEMA);
        return new ApiResponse().description(description)
                .content(new Content().addMediaType("application/json", new MediaType().schema(schema)));
    }
}
