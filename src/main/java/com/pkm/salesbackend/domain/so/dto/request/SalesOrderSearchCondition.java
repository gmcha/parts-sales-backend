package com.pkm.salesbackend.domain.so.dto.request;

import com.pkm.salesbackend.domain.so.entity.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * 발주 요청 목록 조회 필터. (page/size/sort는 Pageable로 별도 처리)
 * 기간 기본값(미지정 시 90일 전~오늘)·최대 365일 검증은 서비스에서 수행.
 */
public record SalesOrderSearchCondition(
        @Schema(description = "통합 검색 (요청번호, 부품 sku/명, 지점명/코드)")
        String keyword,

        @Schema(description = "발주 상태 다중 선택")
        List<Status> statuses,

        @Schema(description = "지점 코드 필터 (본사 전용). 지점 사용자는 무시되고 자기 지점으로 강제")
        String branchCode,

        @Schema(description = "조회 시작일 (YYYY-MM-DD, 기본: 90일 전)")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate startDate,

        @Schema(description = "조회 종료일 (YYYY-MM-DD, 기본: 오늘)")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate endDate
) {}
