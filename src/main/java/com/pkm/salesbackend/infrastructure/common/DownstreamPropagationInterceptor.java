package com.pkm.salesbackend.infrastructure.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;

/**
 * 다운스트림 호출에 현재 요청의 인증·추적 헤더를 전파한다(통신 컨벤션 §3-4).
 *
 * <ul>
 *   <li>{@code Authorization} — 다운스트림이 zero-trust로 JWT를 재검증하므로 그대로 전파(안 하면 401).</li>
 *   <li>{@code X-Request-Id} — 분산 추적 상관관계(에러표준 §9).</li>
 * </ul>
 *
 * <p>⚠️ 현재 Sales는 JWT가 아니라 임시 {@code X-User-Sub} 헤더를 쓴다 → {@code Authorization}가 없을 수 있다.
 * Item 서비스가 인증을 강제하면 다운스트림 401이 날 수 있으니, 통합 환경의 인증 정책을 Phase 0에서 합의할 것.
 * (필요하면 여기서 {@code X-User-Sub}도 함께 전파하도록 확장)
 *
 * <p>시스템 흐름(스케줄러·배치 — 요청 컨텍스트 없음)은 Keycloak client_credentials 토큰 주입이 필요하다(통신 컨벤션 §3-4). 현재 미구현.
 */
@Component
public class DownstreamPropagationInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest req, byte[] body,
                                        ClientHttpRequestExecution exec) throws IOException {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest cur = attrs.getRequest();
            String auth = cur.getHeader(HttpHeaders.AUTHORIZATION);
            if (auth != null) {
                req.getHeaders().set(HttpHeaders.AUTHORIZATION, auth);
            }
            String requestId = cur.getHeader("X-Request-Id");
            if (requestId != null) {
                req.getHeaders().set("X-Request-Id", requestId);
            }
            // 임시 인증 헤더도 함께 전파(Item 서비스가 X-User-Sub로 인증/조회하는 경우 대비).
            String userSub = cur.getHeader("X-User-Sub");
            if (userSub != null) {
                req.getHeaders().set("X-User-Sub", userSub);
            }
        }
        return exec.execute(req, body);
    }
}
