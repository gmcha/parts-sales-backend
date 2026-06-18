package com.pkm.salesbackend.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Clock;

/**
 * 인증 실패(토큰 없음·만료·위조) 401을 ProblemDetail로 통일한다(에러표준 §11(a), code=AUTH_UNAUTHORIZED).
 *
 * <p>{@code AuthenticationEntryPoint}는 응답을 직접 써 커밋하므로 {@code /error}로 가지 않는다
 * → ProblemDetailErrorController(§11(b))의 그물에 안 걸린다. 그래서 여기서 같은 포맷을 명시적으로 쓴다.
 * 401은 {@code WWW-Authenticate}·content-type 제어가 필요해 직접 쓰기가 외려 깔끔하다.
 */
@RequiredArgsConstructor
public class ProblemDetailAuthEntryPoint implements AuthenticationEntryPoint {

    private final JsonMapper jsonMapper;   // tools.jackson.databind.json.JsonMapper — Boot 4 자동구성 빈
    private final Clock clock;

    @Override
    public void commence(HttpServletRequest req, HttpServletResponse res,
                         AuthenticationException ex) throws IOException {
        res.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");   // 401: RFC 7235 권장 헤더
        ProblemDetailHttpWriter.writeProblem(
                res, req, HttpStatus.UNAUTHORIZED, "AUTH_UNAUTHORIZED", "인증이 필요합니다", jsonMapper, clock);
    }
}
