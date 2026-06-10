package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.domain.so.entity.RejectCause;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;
import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record SalesOrderResponse(
        Long id,
        String soNumber,
        String fromWarehouseCode,
        String fromWarehouseName,
        String toWarehouseCode,
        String toWarehouseName,
        Status status,
        OffsetDateTime requestedAt,
        String requestedBy,
        String requestedName,
        OffsetDateTime shippedAt,
        OffsetDateTime deliveredAt,
        String approvedBy,
        String approvedName,
        Long totalAmount,
        String note,
        RejectCause rejectCause,
        String rejectNote,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static SalesOrderResponse from(SalesOrder entity) {
        if (entity == null) return null;

        return SalesOrderResponse.builder()
                .id(entity.getId())
                .soNumber(entity.getSoNumber())
                .fromWarehouseCode(entity.getFromWarehouseCode())
                .fromWarehouseName(entity.getFromWarehouseName())
                .toWarehouseCode(entity.getToWarehouseCode())
                .toWarehouseName(entity.getToWarehouseName())
                .status(entity.getStatus())
                .requestedAt(entity.getRequestedAt())
                .requestedBy(entity.getRequestedBy())
                .requestedName(entity.getRequestedName())
                .shippedAt(entity.getShippedAt())
                .deliveredAt(entity.getDeliveredAt())
                .approvedBy(entity.getApprovedBy())
                .approvedName(entity.getApprovedName())
                .totalAmount(entity.getTotalAmount())
                .note(entity.getNote())
                .rejectCause(entity.getRejectCause())
                .rejectNote(entity.getRejectNote())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
