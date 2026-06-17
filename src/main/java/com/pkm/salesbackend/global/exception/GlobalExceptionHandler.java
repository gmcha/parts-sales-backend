package com.pkm.salesbackend.global.exception;

import com.pkm.salesbackend.domain.so.exception.ForbiddenRoleException;
import com.pkm.salesbackend.domain.so.exception.InsufficientStockException;
import com.pkm.salesbackend.domain.so.exception.InvalidRequestException;
import com.pkm.salesbackend.domain.so.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.domain.so.exception.ItemNotFoundException;
import com.pkm.salesbackend.domain.so.exception.OutboundItemNotFoundException;
import com.pkm.salesbackend.domain.so.exception.SalesOrderNotFoundException;
import com.pkm.salesbackend.domain.so.exception.UserNotFoundException;
import com.pkm.salesbackend.domain.so.exception.WarehouseNotFoundException;
import com.pkm.salesbackend.global.idempotency.ConcurrentRequestException;
import com.pkm.salesbackend.global.idempotency.IdempotencyKeyMismatchException;
import com.pkm.salesbackend.global.idempotency.IdempotencyKeyRequiredException;
import com.pkm.salesbackend.global.exception.dto.ValidationError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private final Clock clock;

    @Override
    protected org.springframework.http.ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {

        org.springframework.http.ResponseEntity<Object> response =
                super.handleExceptionInternal(ex, body, headers, statusCode, request);

        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            Map<String, Object> props = problem.getProperties();
            if (props == null || !props.containsKey("code")) {
                problem.setProperty("code", defaultCode(statusCode));
            }
            problem.setProperty("timestamp", OffsetDateTime.now(clock));
        }
        return response;
    }

    @Override
    protected org.springframework.http.ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {

        // getAllErrors(): 필드 제약(FieldError) + 클래스레벨/글로벌 제약(ObjectError) 모두 포함.
        // 필드 제약은 "필드명: 메시지", 클래스레벨은 내부 바인딩명(objectName) 노출 없이 메시지만 싣는다(에러표준 §6.2).
        // → 클래스레벨 제약 메시지는 어떤 필드가 연관됐는지 self-describing하게 작성할 것.
        String detail = ex.getBindingResult().getAllErrors().stream()
                .map(e -> e instanceof FieldError fe
                        ? fe.getField() + ": " + e.getDefaultMessage()
                        : e.getDefaultMessage())
                .collect(Collectors.joining(", "));

        // errors[]: 필드 매핑용 배열(에러표준 §3.1). 클래스레벨 위반은 field 생략(null → NON_NULL).
        List<ValidationError> errors = ex.getBindingResult().getAllErrors().stream()
                .map(e -> e instanceof FieldError fe
                        ? new ValidationError(fe.getField(), e.getDefaultMessage())
                        : new ValidationError(null, e.getDefaultMessage()))
                .toList();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setProperty("code", "COMMON_INVALID_INPUT");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    // @RequestParam/@PathVariable 제약 위반(Spring 6.1+ 네이티브 메서드 검증). status는 프레임워크가 정해 넘긴다 —
    // 파라미터 검증은 400, 반환값 검증은 500. 응답 의미가 달라 status로 갈라 처리한다(§6.2).
    @Override
    protected org.springframework.http.ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {

        // 반환값 검증 실패(5xx)는 서버 결함 — 파라미터/필드명을 노출하지 않고 원인은 로그로만 남긴다(미처리 예외와 동일 정책).
        if (status.is5xxServerError()) {
            log.error("메서드 반환값 검증 실패", ex);
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "서버 내부 오류가 발생했습니다");
            problem.setProperty("code", "COMMON_INTERNAL_ERROR");
            return handleExceptionInternal(ex, problem, headers, status, request);
        }

        // 파라미터 검증 실패(400) — 각 파라미터명을 field로 errors[]에 매핑.
        List<ValidationError> errors = new ArrayList<>(ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(err -> new ValidationError(
                                result.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .toList());
        // 교차 파라미터 제약(@SupportedValidationTarget(PARAMETERS)) — 특정 필드가 없어 field=null(NON_NULL로 생략).
        ex.getCrossParameterValidationResults()
                .forEach(err -> errors.add(new ValidationError(null, err.getDefaultMessage())));
        String detail = errors.stream()
                .map(e -> (e.field() != null ? e.field() + ": " : "") + e.message())
                .collect(Collectors.joining(", "));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", "COMMON_INVALID_INPUT");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    // 400 — 잘못된 요청 파라미터(기간 초과·페이지 크기 등). @Valid 검증과 구분되는 Sales 도메인 입력 오류.
    // COMMON_INVALID_INPUT은 @Valid 전용이므로 SO_INVALID_INPUT 사용(에러표준 §5 prefix 규칙).
    // IllegalArgumentException은 잡지 않는다(프로그래밍 오류를 400으로 둔갑시키지 않기 위해).
    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidRequestException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage()),
                "SO_INVALID_INPUT");
    }

    @ExceptionHandler(SalesOrderNotFoundException.class)
    public ProblemDetail handleSalesOrderNotFound(SalesOrderNotFoundException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage()),
                "SO_NOT_FOUND");
    }

    @ExceptionHandler(ItemNotFoundException.class)
    public ProblemDetail handleItemNotFound(ItemNotFoundException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()),
                "SO_ITEM_NOT_FOUND");
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()),
                "SO_USER_NOT_FOUND");
    }

    @ExceptionHandler(WarehouseNotFoundException.class)
    public ProblemDetail handleWarehouseNotFound(WarehouseNotFoundException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()),
                "SO_WAREHOUSE_NOT_FOUND");
    }

    @ExceptionHandler(ForbiddenRoleException.class)
    public ProblemDetail handleForbiddenRole(ForbiddenRoleException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage()),
                "SO_FORBIDDEN");
    }

    @ExceptionHandler(InvalidSalesOrderException.class)
    public ProblemDetail handleInvalidSalesOrder(InvalidSalesOrderException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()),
                "SO_INVALID");
    }

    // 422 — 출고 창고 재고 부족으로 승인(출고) 불가.
    @ExceptionHandler(InsufficientStockException.class)
    public ProblemDetail handleInsufficientStock(InsufficientStockException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()),
                "SO_INSUFFICIENT_STOCK");
    }

    // 404 — 출고 창고가 해당 SKU를 미취급(재고 행 없음).
    @ExceptionHandler(OutboundItemNotFoundException.class)
    public ProblemDetail handleOutboundItemNotFound(OutboundItemNotFoundException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage()),
                "SO_OUTBOUND_ITEM_NOT_FOUND");
    }

    // 409 — 낙관적 락 충돌(@Version). 같은 발주를 동시에 수정/제출해 한쪽 변경이 무효화될 때.
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLock(OptimisticLockingFailureException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "다른 사용자가 먼저 처리했습니다. 최신 상태를 다시 불러온 뒤 시도해 주세요."), "SO_CONFLICT");
    }

    // 428 — 위험 명령(approve/deliver)에 Idempotency-Key 헤더 누락 (멱등성 §11).
    @ExceptionHandler(IdempotencyKeyRequiredException.class)
    public ProblemDetail handleIdempotencyKeyRequired(IdempotencyKeyRequiredException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_REQUIRED, e.getMessage()),
                "COMMON_IDEMPOTENCY_KEY_REQUIRED");
    }

    // 422 — 같은 Idempotency-Key, 다른 payload(키 재사용).
    @ExceptionHandler(IdempotencyKeyMismatchException.class)
    public ProblemDetail handleIdempotencyKeyMismatch(IdempotencyKeyMismatchException e) {
        return decorate(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()),
                "COMMON_IDEMPOTENCY_KEY_MISMATCH");
    }

    // 409 — 같은 Idempotency-Key 요청이 처리 중(in-flight). Retry-After로 재시도를 유도한다(§11.4).
    @ExceptionHandler(ConcurrentRequestException.class)
    public org.springframework.http.ResponseEntity<ProblemDetail> handleConcurrentRequest(ConcurrentRequestException e) {
        ProblemDetail problem = decorate(
                ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage()),
                "COMMON_CONCURRENT_REQUEST");
        return org.springframework.http.ResponseEntity.status(HttpStatus.CONFLICT)
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(problem);
    }

    // 503 — 외부 도메인(Item·User·Inventory) 진짜 불가용(5xx·타임아웃·연결 실패). Retry-After로 재시도 유도.
    // 다운스트림 4xx는 여기로 오지 않는다(구현체가 도메인 의미로 변환) — 에러표준 §4.
    @ExceptionHandler(ExternalServiceException.class)
    public org.springframework.http.ResponseEntity<ProblemDetail> handleExternalService(ExternalServiceException e) {
        log.error("외부 도메인 호출 실패", e);
        ProblemDetail problem = decorate(
                ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                        "외부 서비스가 일시적으로 응답하지 않습니다. 잠시 후 다시 시도해 주세요."),
                "SO_DOWNSTREAM_UNAVAILABLE");
        return org.springframework.http.ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "5")
                .body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception e) {
        log.error("처리되지 않은 예외 발생", e);
        return decorate(ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다"), "COMMON_INTERNAL_ERROR");
    }

    private ProblemDetail decorate(ProblemDetail problem, String code) {
        problem.setProperty("code", code);
        problem.setProperty("timestamp", OffsetDateTime.now(clock));
        return problem;
    }

    private String defaultCode(HttpStatusCode status) {
        return status.is5xxServerError() ? "COMMON_INTERNAL_ERROR" : "COMMON_BAD_REQUEST";
    }
}
