package com.pkm.salesbackend.infrastructure.inventory.dto;

import java.time.OffsetDateTime;

/**
 * Inventory 창고 단건 조회({@code GET /api/warehouses/{code}}) 응답 바디(외부 스키마).
 * Sales는 이 중 {@code code·name·type·active}만 도메인 {@link WarehouseInfo}로 매핑한다
 * ({@code id·address·createdAt}는 Sales가 쓰지 않아 버린다 — 외부 스키마 격리).
 */
public record WarehouseApiResponse(
        Long id,
        String code,
        String name,
        String type,
        String address,
        boolean active,
        OffsetDateTime createdAt
) {}
