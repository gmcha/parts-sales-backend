package com.pkm.salesbackend.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Swagger UI에서 "Authorize"로 JWT(Bearer)를 넣어 보호된 API를 호출할 수 있게 한다.
 * Gateway가 붙이는 {@code Authorization: Bearer <access_token>}를 수동으로 흉내 내는 용도.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    static {
        // 컨트롤러의 @AuthenticationPrincipal Jwt 파라미터를 OpenAPI 문서에서 제외한다
        // (springdoc-webmvc 단독엔 security 애드온이 없어 Jwt 게터들이 쿼리 파라미터로 펼쳐지는 걸 방지).
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Jwt.class);
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Sales Backend API")
                        .description("발주(Sales Order) 도메인 API. 보호된 엔드포인트는 우측 상단 Authorize에 JWT를 넣고 호출한다.")
                        .version("v1"))
                // 모든 작업에 기본 적용 → 자물쇠 표시 + 넣은 토큰이 Authorization 헤더로 전송된다.
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME,
                        new SecurityScheme()
                                .name(BEARER_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
