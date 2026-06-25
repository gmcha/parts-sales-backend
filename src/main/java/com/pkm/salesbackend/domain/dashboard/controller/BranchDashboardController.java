package com.pkm.salesbackend.domain.dashboard.controller;

import com.pkm.salesbackend.domain.dashboard.dto.response.BranchTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.service.BranchDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "지점 대시보드 (Branch Dashboard)", description = "지점 대시보드 위젯 데이터 API")
@RestController
@RequiredArgsConstructor
public class BranchDashboardController {

    private final BranchDashboardService branchDashboardService;

    @Operation(
            summary = "지점 대시보드 할 일 목록 조회 [지점·ADMIN]",
            description = "지점 대시보드 할 일 카드 데이터를 반환한다. BRANCH_*는 본인 소속 지점 한정, "
                    + "ADMIN은 warehouseCode로 지정한 지점을 조회하며, warehouseCode=ALL(대소문자 무시)이면 전 지점을 합산해 반환한다(그 외 역할은 403). "
                    + "PENDING_APPROVAL=승인 대기(DRAFT), DELAYED_ARRIVAL=도착 미확인(SHIPPED). "
                    + "탭 카운트 2종과 요청 탭의 오프셋 페이지(content + page·size·totalElements·totalPages, 최신→오래된 순)를 함께 준다. "
                    + "캐시를 도입하지 않아 force=true는 지원하지 않는다(true면 400).")
    @GetMapping("/api/dashboard/branch/todos")
    public BranchTodoListResponse getBranchTodos(
            @Parameter(description = "할 일 탭. PENDING_APPROVAL(기본)·DELAYED_ARRIVAL")
            @RequestParam(required = false) String tab,
            @Parameter(description = "조회 지점(창고) 코드. ADMIN은 필수(없으면 400), ALL이면 전 지점 합산, BRANCH_*는 본인 소속으로 강제되어 무시")
            @RequestParam(required = false) String warehouseCode,
            @Parameter(description = "페이지 번호(0부터). 기본 0")
            @RequestParam(required = false) Integer page,
            @Parameter(description = "페이지 크기. 기본 7, 1~20")
            @RequestParam(required = false) Integer size,
            @Parameter(description = "캐시 무시. 캐시 미도입이라 false만 허용(true면 400). 기본 false")
            @RequestParam(required = false) Boolean force) {

        return branchDashboardService.getBranchTodos(tab, warehouseCode, page, size, force);
    }
}
