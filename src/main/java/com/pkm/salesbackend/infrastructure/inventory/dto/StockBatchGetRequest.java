package com.pkm.salesbackend.infrastructure.inventory.dto;

import java.util.List;

/**
 * Inventory 재고 다건 조회({@code POST /api/stocks/batch-get}) 요청 바디.
 * 조회지만 sku 목록이 URL 길이 한계를 넘을 수 있어 POST + 본문으로 보낸다(멱등키 불필요 — 영속 아님).
 * skus는 1~50개.
 */
public record StockBatchGetRequest(
        String warehouseCode,
        List<String> skus
) {}
