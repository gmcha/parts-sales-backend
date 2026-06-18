package com.pkm.salesbackend.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Clock;

/**
 * 권한 부족 403을 ProblemDetail로 통일한다(에러표준 §11(a), code=AUTH_FORBIDDEN).
 *
 * <p>401(EntryPoint)과 동일 패턴이나 {@code WWW-Authenticate} 헤더는 불필요하다.
 * 참고: Sales의 도메인 인가(본사/지점 + 소속 창고 소유권)는 서비스 계층이 소유하며
 * {@code ForbiddenRoleException}→403 {@code SO_FORBIDDEN}으로 응답한다. 이 핸들러는 시큐리티
 * 필터체인 단계에서 발생하는 인가 거부(AccessDeniedException)의 포맷만 통일한다.
 */
@RequiredArgsConstructor
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    private final JsonMapper jsonMapper;   // tools.jackson.databind.json.JsonMapper — Boot 4 자동구성 빈
    private final Clock clock;

    @Override
    public void handle(HttpServletRequest req, HttpServletResponse res,
                       AccessDeniedException ex) throws IOException {
        ProblemDetailHttpWriter.writeProblem(
                res, req, HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN", "권한이 없습니다", jsonMapper, clock);
    }
}
