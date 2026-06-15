package com.pkm.salesbackend.global.idempotency;

/** 멱등 레코드 상태 — 처리 중(IN_PROGRESS) / 완료(COMPLETED, replay 가능). */
public enum IdempotencyStatus {
    IN_PROGRESS,
    COMPLETED
}
