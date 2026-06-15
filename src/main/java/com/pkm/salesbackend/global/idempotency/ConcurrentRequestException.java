package com.pkm.salesbackend.global.idempotency;

/** 409 — 같은 Idempotency-Key 요청이 처리 중(in-flight). */
public class ConcurrentRequestException extends RuntimeException {
    public ConcurrentRequestException(String message) {
        super(message);
    }
}
