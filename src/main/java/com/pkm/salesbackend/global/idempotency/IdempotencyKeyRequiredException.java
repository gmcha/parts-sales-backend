package com.pkm.salesbackend.global.idempotency;

/** 428 — 위험 명령에 Idempotency-Key 헤더가 누락됨. */
public class IdempotencyKeyRequiredException extends RuntimeException {
    public IdempotencyKeyRequiredException(String message) {
        super(message);
    }
}
