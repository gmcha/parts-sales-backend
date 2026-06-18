package com.pkm.salesbackend.infrastructure.inventory.dto;

import java.util.List;

/**
 * Inventory 지점 입고 처리({@code POST /api/stocks/branch-inbound}) 요청 바디.
 *
 * <p>멱등키(soNumber)는 <b>바디에 넣지 않는다</b> — {@code Idempotency-Key} 헤더로만 전송한다(멱등 규약 §2.1).
 * 바디엔 입고 지점 창고와 항목 같은 도메인 데이터만 담는다.
 */
public record StockBranchInboundRequest(
        String warehouseCode,
        List<Item> items
) {
    public record Item(String sku, int quantity) {}
}
