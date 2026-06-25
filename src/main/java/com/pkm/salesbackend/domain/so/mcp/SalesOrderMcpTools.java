package com.pkm.salesbackend.domain.so.mcp;

import com.pkm.salesbackend.domain.so.dto.request.SalesOrderSearchCondition;
import com.pkm.salesbackend.domain.so.dto.response.BranchSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.HqSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderListResponse;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.domain.so.service.SalesOrderService;
import com.pkm.salesbackend.global.common.PageResponse;
import com.pkm.salesbackend.global.mcp.McpPaging;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 발주(Sales Order) 조회 전용 MCP 도구. AiChat 챗봇이 부팅 시 수집해 자연어 질의에 쓴다(MCP 컨벤션 §5).
 *
 * <p><b>조회만 노출한다.</b> 등록/제출/승인/입고/취소/거절 등 상태 변경(쓰기) 메서드엔 {@code @McpTool}을
 * 붙이지 않는다 — 이것이 노출을 막는 유일한 하드 보장이다(§5-2). 쓰기는 프론트 딥링크 핸드오프 몫.
 *
 * <p><b>인가/소속창고 범위</b>는 위임 대상인 서비스 계층이 그대로 소유한다. {@code /mcp}는 SecurityConfig
 * {@code anyRequest().authenticated()} 아래라 JWT가 필수이고, 전파된 토큰으로 SecurityContext가 채워져
 * 본사/지점 구분·소속 창고 강제가 HTTP 호출과 동일하게 적용된다(별도 분기 없음).
 *
 * <p><b>예외 메시지 주의(§5-5):</b> 여기서 throw하는 예외 메시지는 HTTP 200 + {@code isError:true}로
 * LLM에 그대로 노출된다(우리 ProblemDetail 표준은 안 탄다). 서비스가 던지는 메시지는 사람이 읽을 한국어뿐이라
 * SQL·내부 id·스택이 새지 않는다.
 */
@Component
@RequiredArgsConstructor
public class SalesOrderMcpTools {

    private final SalesOrderService salesOrderService;

    @McpTool(
            description = "발주 요청 목록을 조건으로 조회한다(검색어/상태/지점/기간). 상위 limit건과 전체 건수를 함께 반환하며 "
                    + "page로 다음 페이지를 이어서 조회한다. 정렬은 최신순(updatedAt DESC)으로 서버 고정. "
                    + "본사(ADMIN·HQ_*)는 전체 지점 + branchCode 필터 가능, 지점(BRANCH_*)은 자기 소속 창고로 강제 한정된다.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    public PageResponse<SalesOrderListResponse> searchSalesOrders(
            @McpToolParam(required = false, description = "통합 검색어(발주번호·부품 sku/명·지점명/코드)")
            String keyword,
            @McpToolParam(required = false, description = "발주 상태 다중 선택(DRAFT/REQUESTED/REJECTED/SHIPPED/DELIVERED/CANCELED)")
            List<Status> statuses,
            @McpToolParam(required = false, description = "지점 코드 필터(본사 전용). 지점 사용자는 무시되고 자기 지점으로 강제")
            String branchCode,
            @McpToolParam(required = false, description = "조회 시작일(YYYY-MM-DD, 기본: 90일 전, 최대 365일 범위)")
            LocalDate startDate,
            @McpToolParam(required = false, description = "조회 종료일(YYYY-MM-DD, 기본: 오늘)")
            LocalDate endDate,
            @McpToolParam(required = false, description = "0부터 시작하는 페이지(기본 0)")
            Integer page,
            @McpToolParam(required = false, description = "최대 건수(기본 20, 최대 100)")
            Integer limit) {
        // 서비스가 sort를 updatedAt DESC로 고정하므로 여기선 page/limit만 클램프해 넘긴다.
        SalesOrderSearchCondition condition =
                new SalesOrderSearchCondition(keyword, statuses, branchCode, startDate, endDate);
        return salesOrderService.getSalesOrders(
                condition, PageRequest.of(McpPaging.page(page), McpPaging.clampLimit(limit)));
    }

    @McpTool(
            description = "발주 요청 1건을 발주번호(soNumber)로 상세 조회한다(라인·수량·상태·스냅샷). "
                    + "본사(ADMIN·HQ_*)는 전체, 지점(BRANCH_*)은 자기 소속 창고의 발주만 조회 가능. "
                    + "includeStock=true면 라인별 재고를 Inventory에서 조회해 채우고(교차 호출), 기본 false면 stock=null로 빠르게 반환한다.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    public SalesOrderDetailResponse getSalesOrderDetail(
            @McpToolParam(description = "발주 번호(예: SO-2026-0123)")
            String soNumber,
            @McpToolParam(required = false, description = "라인별 재고 포함 여부. true면 Inventory 교차 조회, 기본 false면 stock=null")
            Boolean includeStock) {
        return salesOrderService.getSalesOrderDetail(soNumber, Boolean.TRUE.equals(includeStock));
    }

    @McpTool(
            description = "본사(HQ) 발주 KPI 3종을 전 지점 전역 집계해 반환한다. 본사(ADMIN·HQ_*)만 조회 가능. "
                    + "totalActiveCount=활성 발주 수(DRAFT·CANCELED·REJECTED 제외), pendingApprovalCount=승인 대기 수(REQUESTED), "
                    + "recentRejectedCount=최근 7일 판매 거절 수(rejectedAt 기준).",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    public HqSalesOrderKpiResponse getHqSalesOrderKpis() {
        // MCP는 전 지점 전역 집계 의도 — warehouseCode 없이(null) 호출.
        return salesOrderService.getHqKpis(null);
    }

    @McpTool(
            description = "지점(Branch) 발주 KPI 5종을 집계해 반환한다. 지점(BRANCH_*)·ADMIN만 조회 가능. "
                    + "BRANCH_*는 본인 소속 창고 한정(warehouseCode 무시), ADMIN은 warehouseCode로 지정한 지점을 집계(없으면 오류). "
                    + "totalActiveCount=전체 발주 수(CANCELED·REJECTED 제외, DRAFT 포함), "
                    + "pendingBranchApprovalCount=지점 승인 대기 수(DRAFT), pendingHqApprovalCount=본사 승인 대기 수(REQUESTED), "
                    + "pendingArrivalCount=도착 대기 수(SHIPPED), recentReceivedCount=최근 7일 입고 수(receivedAt 기준).",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    public BranchSalesOrderKpiResponse getBranchSalesOrderKpis(
            @McpToolParam(required = false, description = "조회 지점(창고) 코드. ADMIN은 필수, BRANCH_*는 본인 소속으로 강제되어 무시")
            String warehouseCode) {
        return salesOrderService.getBranchKpis(warehouseCode);
    }
}
