package com.pkm.salesbackend.domain.so.dto.response;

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
        long totalAmount,
        Status status
) {
}
