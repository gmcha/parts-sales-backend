package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;

import java.time.OffsetDateTime;

/**
 * 발주 요청 목록 항목. itemCount·totalQuantity는 라인 집계에서 주입.
 */
public record SalesOrderListResponse(
        String soNumber,
        String fromWarehouseCode,
        String fromWarehouseName,
        String requesterName,
        OffsetDateTime requestedAt,
        long itemCount,
        long totalQuantity,
        Status status
) {
    public static SalesOrderListResponse of(SalesOrder o, long itemCount, long totalQuantity) {
        return new SalesOrderListResponse(
                o.getSoNumber(),
                o.getFromWarehouseCode(),
                o.getFromWarehouseName(),
                o.getRequestedName(),
                o.getRequestedAt(),
                itemCount,
                totalQuantity,
                o.getStatus()
        );
    }
}
