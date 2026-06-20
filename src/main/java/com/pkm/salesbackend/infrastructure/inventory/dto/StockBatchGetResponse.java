package com.pkm.salesbackend.infrastructure.inventory.dto;

import java.util.List;

/**
 * Inventory 재고 다건 조회({@code POST /api/stocks/batch-get}) 응답 바디.
 *
 * <p>{@code content}는 요청 sku 중 <b>해당 창고에 재고 행이 있는 것만</b> 담긴다(없는 sku는 생략 — 404 아님).
 * 호출 측이 생략된 sku를 0/미취급으로 정규화한다. 창고는 요청에 이미 있으므로 echo하지 않는다.
 *
 * <p>{@code status}는 Inventory가 계산해 응답한다(가용 = 현재고 − 예약 기준: &le; 0이면 NONE(품절),
 * 0 &lt; 가용 &lt; 안전재고면 SHORTAGE, 그 외 NORMAL).
 */
public record StockBatchGetResponse(
        List<Item> content
) {
    public record Item(
            String sku,
            int currentStock,
            int availableStock,
            int safetyStock,
            StockStatus status
    ) {}
}
