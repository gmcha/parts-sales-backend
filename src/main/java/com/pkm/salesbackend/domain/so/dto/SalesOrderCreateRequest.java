package com.pkm.salesbackend.domain.so.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;


import java.util.List;

// fromWarehouseCode는 받지 않는다 — 요청자(BRANCH_STAFF)의 tenancyId(=창고코드)에서 서버가 도출.
public record SalesOrderCreateRequest(
        @Size(max = 500) String note,
        @Valid @Size(max = 50, message = "발주 라인은 최대 50개까지 가능합니다.")
        List<SalesOrderLineRequest> lines   // DRAFT는 null/empty 허용, REQUESTED는 서비스에서 검증
) {}
