package com.pkm.salesbackend.domain.so.dto.response;

import com.pkm.salesbackend.domain.so.entity.RejectCause;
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
}
