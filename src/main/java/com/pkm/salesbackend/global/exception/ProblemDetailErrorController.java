package com.pkm.salesbackend.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.autoconfigure.error.AbstractErrorController;
import org.springframework.boot.webmvc.error.ErrorAttributes;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 필터단 {@code sendError}(본문 상한 413·415·정적 리소스 404 등)나 컨테이너 에러가 {@code /error}로
 * 떨어질 때 ProblemDetail로 통일한다(에러표준 §11(b)). 이 경로는 {@code @RestControllerAdvice}
 * (DispatcherServlet 범위)를 안 거치므로 별도 정규화가 필요하다.
 *
 * <p>{@code ResponseEntity<ProblemDetail>} 반환이라 자동구성 매퍼의 믹스인이 {@code code}·{@code timestamp}를
 * top-level로 평탄화 → advice·보안 핸들러와 동일 모양으로 수렴한다.
 *
 * <p>{@code ErrorController} 빈이라 기본 {@code BasicErrorController}가 {@code @ConditionalOnMissingBean}으로
 * 물러난다(화이트라벨 HTML 제거 — API 서비스라 무관).
 */
@RestController
public class ProblemDetailErrorController extends AbstractErrorController {

    private final Clock clock;
    private final MessageSource messageSource;

    public ProblemDetailErrorController(ErrorAttributes errorAttributes, Clock clock, MessageSource messageSource) {
        super(errorAttributes);
        this.clock = clock;
        this.messageSource = messageSource;
    }

    @RequestMapping("${server.error.path:/error}")
    public ResponseEntity<ProblemDetail> handle(HttpServletRequest request) {
        HttpStatus status = getStatus(request);
        // /error에 에러 상태 없이 도달(드물게 2xx/3xx)하면 500으로 정규화 — 성공 상태 ProblemDetail 방지.
        if (!status.isError()) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        Map<String, Object> attrs = getErrorAttributes(request, ErrorAttributeOptions.defaults());
        // 필터단/컨테이너 에러엔 예외 메시지가 없으므로 detail을 messages.properties의 error.<status>에서 가져온다(키 없으면 상태군 폴백).
        String fallback = status.is5xxServerError() ? "서버 내부 오류가 발생했습니다" : "요청을 처리할 수 없습니다";
        String detail = messageSource.getMessage(
                "error." + status.value(), null, fallback, LocaleContextHolder.getLocale());

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setInstance(URI.create(String.valueOf(attrs.getOrDefault("path", request.getRequestURI()))));
        // fallback code는 6장 defaultCode와 동일 규칙(5xx→INTERNAL, 그 외→BAD_REQUEST).
        pd.setProperty("code", status.is5xxServerError() ? "COMMON_INTERNAL_ERROR" : "COMMON_BAD_REQUEST");
        pd.setProperty("timestamp", OffsetDateTime.now(clock));
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(pd);
    }
}
