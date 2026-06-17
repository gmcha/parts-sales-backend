package com.pkm.salesbackend.domain.so.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 발주 요청 승인(=출고) 요청.
 * 출고 창고(toWarehouse)는 프론트가 코드만 전달하고, 백엔드가 존재·활성을 검증한 뒤
 * 이름은 Inventory에서 조회한 값(스냅샷)으로 기록한다.
 */
public record SalesOrderApproveRequest(
        @Schema(description = "출고 창고 코드 (예: WH-HQ-001)", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "출고 창고 코드는 필수입니다.")
        String toWarehouseCode
) {}
