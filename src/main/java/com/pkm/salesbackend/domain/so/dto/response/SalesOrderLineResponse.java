package com.pkm.salesbackend.domain.so.dto.response;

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
        Long lineAmount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
