package com.pkm.salesbackend.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * 필터단(시큐리티) 예외 401/403을 advice·{@code /error} 정규화기와 동일한
 * {@code application/problem+json}(code·timestamp top-level 평탄화)으로 직접 쓰는 공용 헬퍼(에러표준 §11(a)).
 *
 * <p>반드시 자동구성 {@link JsonMapper}(Jackson 3, Boot 4 자동구성 빈)로 직렬화해야 advice(MVC) 경로와
 * 같은 모양이 된다 — Spring이 이 매퍼에 단 ProblemDetail 믹스인이 {@code properties}(code·timestamp)를
 * top-level로 평탄화한다. {@code new JsonMapper()}로 만들면 {@code {"properties":{...}}}로 중첩돼 어긋난다.
 */
final class ProblemDetailHttpWriter {

    private ProblemDetailHttpWriter() {
    }

    static void writeProblem(HttpServletResponse res, HttpServletRequest req, HttpStatus status,
                             String code, String detail, JsonMapper jsonMapper, Clock clock) throws IOException {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setInstance(URI.create(req.getRequestURI()));   // 필터단은 instance 자동 채움 X → 직접 세팅
        pd.setProperty("code", code);
        pd.setProperty("timestamp", OffsetDateTime.now(clock));
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(res.getOutputStream(), pd);
    }
}
