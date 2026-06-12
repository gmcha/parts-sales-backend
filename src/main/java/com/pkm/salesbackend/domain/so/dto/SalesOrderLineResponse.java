package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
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
    public static SalesOrderLineResponse from(SalesOrderLine entity) {
        if (entity == null) return null;

        return SalesOrderLineResponse.builder()
                .id(entity.getId())
                .salesOrderId(entity.getSalesOrder() != null ? entity.getSalesOrder().getId() : null)
                .soNumber(entity.getSoNumber())
                .lineNo(entity.getLineNo())
                .sku(entity.getSku())
                .nameSnapshot(entity.getNameSnapshot())
                .unitPriceSnapshot(entity.getUnitPriceSnapshot())
                .unitSnapshot(entity.getUnitSnapshot())
                .quantity(entity.getQuantity())
                .fulfilledQuantity(entity.getFulfilledQuantity())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
