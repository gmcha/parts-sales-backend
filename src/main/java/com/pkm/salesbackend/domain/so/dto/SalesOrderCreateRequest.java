package com.pkm.salesbackend.domain.so.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SalesOrderCreateRequest(
        @NotBlank String fromWarehouseCode,
        @NotBlank String fromWarehouseName,
        @Size(max = 500) String note,
        @Valid List<SalesOrderLineRequest> lines   // DRAFT는 null/empty 허용, REQUESTED는 서비스에서 검증
) {}
