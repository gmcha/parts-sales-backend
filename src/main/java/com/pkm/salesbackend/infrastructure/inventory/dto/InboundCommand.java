package com.pkm.salesbackend.infrastructure.inventory.dto;

import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * Inventory에 보내는 지점 입고 처리(재고 차감) 커맨드. (SO 도착 확인 → 지점 창고 재고 +)
 * Inventory 측 StockBranchInboundRequest로 매핑되며, 전 항목 성공 또는 전체 실패(all-or-nothing) 계약이다.
 * 지점이 처음 취급하는 sku는 Inventory가 재고 행을 자동 생성한다.
 * soNumber는 재시도 멱등키로 사용된다.
 */
public record InboundCommand(
        String warehouseCode,
        String soNumber,
        List<Item> items
) {
    public record Item(String sku, @Positive int quantity) {}
}
