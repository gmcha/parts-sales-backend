package com.pkm.salesbackend.infrastructure.inventory.dto;

/**
 * Sales 도메인이 Inventory의 Stock 정보를 받을 때 쓰는 DTO. 외부 응답 스키마와 분리.
 * 특정 창고(warehouseCode) × SKU 단위의 재고 현황.
 *
 * <ul>
 *   <li>{@code currentStock} — 현재고(물리적으로 창고에 있는 수량).</li>
 *   <li>{@code availableStock} — 가용 = 현재고 − 예약. Inventory에 컬럼으로 저장되지 않고 계산되어 응답되는 값.</li>
 *   <li>{@code safetyStock} — 창고별 안전재고.</li>
 *   <li>{@code status} — 가용 &le; 0이면 NONE(품절), 0 &lt; 가용 &lt; 안전재고면 SHORTAGE, 그 외 NORMAL(Inventory generated column).</li>
 * </ul>
 */
public record StockInfo(
        String sku,
        int currentStock,
        int availableStock,
        int safetyStock,
        StockStatus status
) {
    /** 해당 창고에 재고 행이 없을 때의 기본값(현재고·가용·안전재고 0, 상태 NORMAL). */
    public static StockInfo empty(String sku) {
        return new StockInfo(sku, 0, 0, 0, StockStatus.NORMAL);
    }
}
