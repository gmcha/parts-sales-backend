package com.pkm.salesbackend.global.idempotency;

/** 422 — 같은 Idempotency-Key로 다른 payload가 전송됨(키 재사용). */
public class IdempotencyKeyMismatchException extends RuntimeException {
    public IdempotencyKeyMismatchException(String message) {
        super(message);
    }
}
