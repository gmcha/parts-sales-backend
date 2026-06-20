package com.pkm.salesbackend.infrastructure.inventory.dto;

/**
 * Inventory의 Stock 상태. 가용(현재고−예약) 기준으로 분기된다:
 * 가용 &le; 0이면 NONE(품절), 0 &lt; 가용 &lt; 안전재고면 SHORTAGE, 그 외 NORMAL.
 * Inventory에서 generated column(STORED)으로 계산되는 값을 그대로 받는다.
 */
public enum StockStatus {
    NORMAL,
    SHORTAGE,
    NONE
}
