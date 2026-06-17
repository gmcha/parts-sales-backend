package com.pkm.salesbackend.domain.so.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;


import java.util.List;

// fromWarehouseCode는 받지 않는다 — 요청자(BRANCH_STAFF)의 tenancyId(=창고코드)에서 서버가 도출.
public record SalesOrderCreateRequest(
        @Size(max = 500) String note,
        @Schema(description = "발주 라인 목록. 최대 50개까지 가능. DRAFT는 비어 있어도 되고, 제출 시 1개 이상이어야 한다.")
        @Valid @Size(max = 50, message = "발주 라인은 최대 50개까지 가능합니다.")
        List<SalesOrderLineRequest> lines   // DRAFT는 null/empty 허용, REQUESTED는 서비스에서 검증
) {}
