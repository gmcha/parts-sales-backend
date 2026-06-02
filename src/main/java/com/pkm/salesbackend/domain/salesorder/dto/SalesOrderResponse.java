package com.pkm.salesbackend.domain.salesorder.dto;

import com.pkm.salesbackend.domain.salesorder.domain.SalesOrder;
import com.pkm.salesbackend.domain.salesorder.domain.Status;
import lombok.Builder;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

@Builder
//@JsonInclude(JsonInclude.Include.NON_NULL) // 값이 null인 필드는 JSON 응답 결과에서 자동으로 제외함
public record SalesOrderResponse(
        Long id,
        String soNumber,
        String fromWarehouseCode,
        String toWarehouseCode,
        Status status,
        LocalDateTime requestedAt,
        String requestedBy,
        LocalDateTime shippedAt,
        LocalDateTime deliveredAt,
        String approvedBy,
        BigInteger totalAmount,
        String note,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    // 💡 Entity 객체를 DTO로 안전하고 편리하게 변환하기 위한 정적 팩토리 메서드 추가
    public static SalesOrderResponse from(SalesOrder entity) {
        if (entity == null) return null;

        return SalesOrderResponse.builder()
                .id(entity.getId())
                .soNumber(entity.getSoNumber())
                .fromWarehouseCode(entity.getFromWarehouseCode())
                .toWarehouseCode(entity.getToWarehouseCode())
                .status(entity.getStatus())
                .requestedAt(entity.getRequestedAt())
                .requestedBy(entity.getRequestedBy())
                .shippedAt(entity.getShippedAt())
                .deliveredAt(entity.getDeliveredAt())
                .approvedBy(entity.getApprovedBy())
                .totalAmount(entity.getTotalAmount())
                .note(entity.getNote())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}