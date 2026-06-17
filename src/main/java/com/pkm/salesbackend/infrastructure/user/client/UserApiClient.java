package com.pkm.salesbackend.infrastructure.user.client;

import com.pkm.salesbackend.infrastructure.user.dto.UserApiResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * User 서비스 HTTP 호출 규약(@HttpExchange 선언형). 인프라 소유 — 도메인은 이 존재를 모른다.
 *
 * <p>{@code GET /api/users/me} (USER-010) — 신원은 전파된 JWT에서 결정한다(요청 파라미터 없음,
 * Keycloak 컨벤션 §9·§12). 인증 사용자에 대응하는 User 레코드가 없으면 404.
 */
@HttpExchange("/api/users")
public interface UserApiClient {

    @GetExchange("/me")
    UserApiResponse getMe();
}
