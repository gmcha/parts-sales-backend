package com.pkm.salesbackend.infrastructure.item.dto;

/**
 * Item 단건 조회({@code GET /api/items/{sku}}, Item-002)의 외부 응답 스키마.
 * 도메인 DTO({@link ItemInfo})와 분리해 외부 변경이 도메인까지 전파되지 않게 격리한다.
 *
 * <p>Sales가 실제로 쓰는 건 sku·name·unitPrice·unit·active 뿐이지만, 외부 스키마를 그대로 받아 격리 지점으로 둔다.
 * (category·safetyStock·createdAt 등은 Item 소유 정보 — Sales는 매핑 시 버린다.)
 * createdAt은 날짜 문자열("2026-03-11")이고 미사용이라 String으로 받는다.
 */
public record ItemApiResponse(
        Long id,
        String sku,
        String name,
        String category,
        String unit,
        Integer safetyStock,
        Integer unitPrice,
        boolean active,
        String createdAt
) {}
