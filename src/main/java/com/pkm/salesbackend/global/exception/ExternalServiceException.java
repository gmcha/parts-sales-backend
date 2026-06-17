package com.pkm.salesbackend.global.exception;

/**
 * 외부 도메인 호출이 진짜 불가용일 때(5xx·타임아웃·연결 실패) 던지는 인프라 예외.
 * GlobalExceptionHandler가 503(+Retry-After)으로 매핑한다(에러표준 §4 — 다운스트림 4xx를 503으로 뭉개지 말 것).
 */
public class ExternalServiceException extends RuntimeException {
    public ExternalServiceException(String message, Throwable cause) {
        super(message, cause);
    }

    /** 원인 예외 없이 비정상 응답(예: 2xx인데 바디가 없음 = 계약 위반)을 알릴 때. */
    public ExternalServiceException(String message) {
        super(message);
    }
}
