package com.pkm.salesbackend.domain.so.dto.request;

import com.pkm.salesbackend.domain.so.dto.validation.RejectNoteRequiredWhenOther;
import com.pkm.salesbackend.domain.so.entity.RejectCause;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 발주 요청 거절 요청. rejectCause는 필수, rejectNote는 선택(자유 서술).
 * 단, rejectCause가 OTHER(기타)인 경우 rejectNote는 필수다.
 */
@RejectNoteRequiredWhenOther
public record SalesOrderRejectRequest(
        @Schema(
                description = """
                        거절 사유 코드.
                        - INSUFFICIENT_STOCK: 재고 부족
                        - POLICY_VIOLATION: 정책 위반
                        - DUPLICATE_REQUEST: 중복 요청
                        - OTHER: 기타""",
                requiredMode = Schema.RequiredMode.REQUIRED,
                allowableValues = {"INSUFFICIENT_STOCK", "POLICY_VIOLATION", "DUPLICATE_REQUEST", "OTHER"},
                example = "INSUFFICIENT_STOCK")
        @NotNull(message = "거절 사유는 필수입니다.")
        RejectCause rejectCause,

        @Schema(description = "거절 사유 메모(자유 서술, 최대 500자). rejectCause가 OTHER인 경우 필수.")
        @Size(max = 500, message = "거절 사유 메모는 최대 500자까지 입력할 수 있습니다.")
        String rejectNote
) {}
