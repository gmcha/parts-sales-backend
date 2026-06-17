package com.pkm.salesbackend.domain.so.dto;

import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record SalesOrderLineResponse(
        Long id,
        Long salesOrderId,
        String soNumber,
        Long lineNo,
        String sku,
        String nameSnapshot,
        Integer unitPriceSnapshot,
        String unitSnapshot,
        Integer quantity,
        Integer fulfilledQuantity,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
