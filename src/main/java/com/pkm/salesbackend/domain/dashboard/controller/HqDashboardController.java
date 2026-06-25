package com.pkm.salesbackend.domain.dashboard.controller;

import com.pkm.salesbackend.domain.dashboard.dto.response.HqTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.service.HqDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "본사 대시보드 (HQ Dashboard)", description = "본사 대시보드 위젯 데이터 API")
@RestController
@RequiredArgsConstructor
public class HqDashboardController {

    private final HqDashboardService hqDashboardService;

    @Operation(
            summary = "본사 대시보드 할 일 목록 조회 [본사]",
            description = "본사 대시보드 할 일 카드 데이터를 반환한다(본사 사용자 ADMIN·HQ 한정). "
                    + "warehouseCode 미지정·ALL(대소문자 무시)이면 전 지점 전역 집계, 특정 창고 코드면 해당 창고(fromWarehouseCode) 한정 집계. "
                    + "지점 승인 대기(REQUESTED) 발주의 카운트(branchApprovalCount)와 "
                    + "오프셋 페이지(content + page·size·totalElements·totalPages, 최신→오래된 순)를 함께 준다. "
                    + "캐시를 도입하지 않아 force=true는 지원하지 않는다(true면 400).")
    @GetMapping("/api/dashboard/hq/todos/sales")
    public HqTodoListResponse getHqTodos(
            @Parameter(description = "집계 대상 창고 코드. 미지정·ALL이면 전 지점 전역 집계, 특정 코드면 그 창고 한정")
            @RequestParam(required = false) String warehouseCode,
            @Parameter(description = "페이지 번호(0부터). 기본 0")
            @RequestParam(required = false) Integer page,
            @Parameter(description = "페이지 크기. 기본 7, 1~20")
            @RequestParam(required = false) Integer size,
            @Parameter(description = "캐시 무시. 캐시 미도입이라 false만 허용(true면 400). 기본 false")
            @RequestParam(required = false) Boolean force) {

        return hqDashboardService.getHqTodos(warehouseCode, page, size, force);
    }
}
