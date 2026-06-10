package com.pkm.salesbackend.infrastructure.inventory.dto;

/**
 * Sales 도메인이 Inventory의 Stock 정보를 받을 때 쓰는 DTO. 외부 응답 스키마와 분리.
 * 특정 창고(warehouseCode) × SKU 단위의 재고 수량.
 */
public record StockInfo(
        String sku,
        int currentStock,
        int safetyStock
) {}
