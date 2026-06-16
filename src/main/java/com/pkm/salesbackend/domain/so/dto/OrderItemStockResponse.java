package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockStatus;
import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;

/**
 * 발주 등록/수정(DRAFT) 폼에서 아이템 1건을 선택했을 때 채울 컨텍스트.
 * 선택한 부품의 기본 정보(Item 도메인)와 요청자 소속 창고의 해당 부품 재고(Inventory 도메인)를 합쳐 내려준다.
 *
 * <ul>
 *   <li>{@code item} — Item 서비스에서 조회한 부품명·SKU·단위.</li>
 *   <li>{@code stock} — 요청자 소속 창고 기준 현재고·가용·안전재고·상태(Inventory). 재고 행이 없으면 0·NORMAL.</li>
 * </ul>
 */
public record OrderItemStockResponse(
        String warehouseCode,
        Item item,
        Stock stock
) {
    /** 선택한 부품의 기본 정보(Item 도메인). */
    public record Item(String sku, String name, String unit) {}

    /**
     * 요청자 소속 창고 기준 재고(Inventory 도메인).
     * availableStock(가용)은 컬럼이 아니라 현재고−예약 계산값이다.
     */
    public record Stock(int currentStock, int availableStock, int safetyStock, StockStatus status) {}

    public static OrderItemStockResponse of(String warehouseCode, ItemInfo item, StockInfo stock) {
        return new OrderItemStockResponse(
                warehouseCode,
                new Item(item.sku(), item.name(), item.unit()),
                new Stock(stock.currentStock(), stock.availableStock(), stock.safetyStock(), stock.status())
        );
    }
}
