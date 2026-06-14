package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.infrastructure.inventory.dto.InboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.OutboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface SalesInventoryClient {
    Optional<WarehouseInfo> findWarehouseByCode(String code);

    /**
     * 출고 처리(재고 차감) 요청 — 발주 승인 시 출고 창고 재고를 차감한다.
     * 전 항목 성공 또는 전체 실패(all-or-nothing). 성공 시 정상 반환, 실패 시 구현체가 예외를 던진다.
     */
    void requestOutbound(@NotNull OutboundCommand command);

    /**
     * 지점 입고 처리(재고 증가) 요청 — 발주 도착 확인(입고 등록) 시 수령 지점 창고 재고를 증가시킨다.
     * 전 항목 성공 또는 전체 실패(all-or-nothing). 성공 시 정상 반환, 실패 시 구현체가 예외를 던진다.
     */
    void requestInbound(@NotNull InboundCommand command);

    /**
     * 특정 창고의 여러 SKU 재고를 한 번에 조회 (N+1 방지). key = sku.
     *
     * <p>계약(전제조건): {@code warehouseCode}·{@code skus} 모두 not null,
     * {@code skus}는 비어 있지 않고 각 원소도 not null이어야 한다. 위반 시 구현체가 거부한다.
     *
     * <p>반환: 요청한 모든 sku에 대해 항목을 채운다. 해당 창고에 재고 행이 없으면 0(Stock DEFAULT)으로 반환.
     */
    Map<String, StockInfo> findStocks(
            @NotNull String warehouseCode,
            @NotEmpty Collection<@NotNull String> skus);
}
