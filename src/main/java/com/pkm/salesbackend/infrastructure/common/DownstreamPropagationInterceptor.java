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
 * Item 서비스가 인증을 강제하면 다운스트림 401이 날 수 있으니, 통합 환경의 인증 정책을 합의할 것.
 *
 * <p>‼️ {@code X-User-Sub}는 <b>전파하지 않는다</b>. 인바운드 요청에서 검증 없이 받은 spoofable한 신원 헤더를
 * 다운스트림으로 넘기면 신원 위조가 전이된다. Item은 {@code Authorization: Bearer}로 인증하지 X-User-Sub를 쓰지 않는다.
 * (Sales 인그레스가 외부 트래픽의 X-User-Sub를 검증/제거하는 책임은 게이트웨이·보안 도입(§12) 몫.)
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
            // X-User-Sub는 의도적으로 전파하지 않는다(spoofable 신원 헤더 — 클래스 주석 참조).
        }
        return exec.execute(req, body);
    }
}
