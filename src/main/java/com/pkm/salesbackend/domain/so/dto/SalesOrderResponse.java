package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.domain.so.entity.RejectCause;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;
import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record SalesOrderResponse(
        Long id,
        Long version,
        String soNumber,
        String fromWarehouseCode,
        String fromWarehouseName,
        String toWarehouseCode,
        String toWarehouseName,
        Status status,
        OffsetDateTime draftAt,
        String draftBy,
        String draftName,
        OffsetDateTime requestedAt,
        String requestedBy,
        String requestedName,
        OffsetDateTime canceledAt,
        String canceledBy,
        String canceledName,
        OffsetDateTime approvedAt,
        String approvedBy,
        String approvedName,
        OffsetDateTime rejectedAt,
        String rejectedBy,
        String rejectedName,
        OffsetDateTime shippedAt,
        OffsetDateTime receivedAt,
        String receivedBy,
        String receivedName,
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
                .version(entity.getVersion())
                .soNumber(entity.getSoNumber())
                .fromWarehouseCode(entity.getFromWarehouseCode())
                .fromWarehouseName(entity.getFromWarehouseName())
                .toWarehouseCode(entity.getToWarehouseCode())
                .toWarehouseName(entity.getToWarehouseName())
                .status(entity.getStatus())
                .draftAt(entity.getDraftAt())
                .draftBy(entity.getDraftBy())
                .draftName(entity.getDraftName())
                .requestedAt(entity.getRequestedAt())
                .requestedBy(entity.getRequestedBy())
                .requestedName(entity.getRequestedName())
                .canceledAt(entity.getCanceledAt())
                .canceledBy(entity.getCanceledBy())
                .canceledName(entity.getCanceledName())
                .approvedAt(entity.getApprovedAt())
                .approvedBy(entity.getApprovedBy())
                .approvedName(entity.getApprovedName())
                .rejectedAt(entity.getRejectedAt())
                .rejectedBy(entity.getRejectedBy())
                .rejectedName(entity.getRejectedName())
                .shippedAt(entity.getShippedAt())
                .receivedAt(entity.getReceivedAt())
                .receivedBy(entity.getReceivedBy())
                .receivedName(entity.getReceivedName())
                .totalAmount(entity.getTotalAmount())
                .note(entity.getNote())
                .rejectCause(entity.getRejectCause())
                .rejectNote(entity.getRejectNote())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
