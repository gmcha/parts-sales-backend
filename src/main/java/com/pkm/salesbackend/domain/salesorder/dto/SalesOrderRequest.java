package com.pkm.salesbackend.domain.salesorder.dto;

import com.pkm.salesbackend.domain.salesorder.domain.Status;

import java.time.LocalDateTime;

public record SalesOrderRequest(
        String soNumber,

        String fromWarehouseCode,

        String toWarehouseCode,

        Status status,

        LocalDateTime requestedAt,

        String requestedBy,

        Long totalAmount

//        Urgency urgency
) {}
