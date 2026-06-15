package com.pkm.salesbackend.infrastructure.item.dto;

import java.util.List;

/**
 * Item 배치 조회({@code POST /api/items/batch}, Item-008) 응답 바디.
 * {@code items}는 요청 SKU 중 <b>존재하는 것만</b> 담기며(없는 SKU는 누락), <b>비활성(active=false)도 포함</b>된다.
 * 순서는 보장되지 않는다.
 */
public record ItemBatchResponse(List<Item> items) {

    public record Item(
            String sku,
            String name,
            Integer unitPrice,
            String unit,
            boolean active
    ) {}
}
