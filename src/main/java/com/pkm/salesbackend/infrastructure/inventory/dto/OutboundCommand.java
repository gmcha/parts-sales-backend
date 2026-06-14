package com.pkm.salesbackend.infrastructure.inventory.dto;

import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * Inventory에 보내는 출고 처리(재고 차감) 커맨드. (SO 승인 → 출고 창고 재고 −)
 * Inventory 측 StockOutboundRequest로 매핑되며, 전 항목 성공 또는 전체 실패(all-or-nothing) 계약이다.
 * soNumber는 재시도 멱등키로 사용된다(동일 승인 재시도 시 동일 값 전송).
 */
public record OutboundCommand(
        String warehouseCode,
        String soNumber,
        List<Item> items
) {
    public record Item(String sku, @Positive int quantity) {}
}
