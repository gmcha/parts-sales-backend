package com.pkm.salesbackend.domain.so.entity;

public enum Status {
    DRAFT,
    REQUESTED,
    // 승인(HQ_MANAGER·ADMIN)은 곧바로 출고로 이어진다 — 별도 APPROVED 상태 없이 REQUESTED→SHIPPED.
    // 승인 행위자·시각은 approved_* 컬럼에 기록된다.
    REJECTED,
    SHIPPED,
    DELIVERED,
    CANCELED
}
