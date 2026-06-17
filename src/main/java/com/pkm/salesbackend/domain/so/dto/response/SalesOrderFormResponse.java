package com.pkm.salesbackend.domain.so.dto.response;

/**
 * 발주 요청 등록 폼 진입 시 미리 채울 컨텍스트.
 * 요청자(지점 사용자)의 소속 창고를 서버가 결정해 내려준다 — 프론트가 임의 창고를 선택할 수 없음.
 */
public record SalesOrderFormResponse(
        String fromWarehouseCode,
        String fromWarehouseName
) {}
