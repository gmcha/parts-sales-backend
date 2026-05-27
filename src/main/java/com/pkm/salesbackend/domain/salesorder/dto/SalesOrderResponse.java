package com.pkm.salesbackend.domain.salesorder.dto;

import com.pkm.salesbackend.domain.salesorder.domain.Status;
import com.pkm.salesbackend.domain.salesorder.domain.Urgency;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Builder
public record SalesOrderResponse(
        Long id,

        String soNumber,

        String fromWarehouseCode,

        String toWarehouseCode,

        Status status,

        LocalDateTime requestedAt,

        String requestedBy,

        Long totalAmount,

        Urgency urgency
) {}