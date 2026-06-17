package com.pkm.salesbackend.domain.so.controller;

import com.pkm.salesbackend.domain.so.dto.response.BranchSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.HqSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.OrderItemStockResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderApproveRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderAvailabilityResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderRejectRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderListResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderSearchCondition;
import com.pkm.salesbackend.domain.so.service.SalesOrderLineService;
import com.pkm.salesbackend.domain.so.service.SalesOrderService;
import com.pkm.salesbackend.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "발주 요청 (Sales Order)", description = "지점 발주 요청 등록·제출·조회 API")
@RestController
@RequiredArgsConstructor
public class SalesOrderController {

    private final SalesOrderService salesOrderService;
    private final SalesOrderLineService salesOrderLineService;

    @Operation(
            summary = "SalesOrder 목록 조회(테스트용)",
            description = "발주 전체를 원본 SalesOrderResponse로 오프셋 페이징 조회한다. (디버그/임시 엔드포인트)")
    @GetMapping("/salesorders")
    public ResponseEntity<PageResponse<SalesOrderResponse>> getSalesOrderList(
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(salesOrderService.getSalesOrderList(pageable));
    }

    @Operation(
            summary = "발주 요청 목록 조회 [본사/지점 공통]",
            description = "발주 요청 목록을 오프셋 페이징으로 조회한다. "
                    + "본사(ADMIN·HQ_*)는 전체 지점 조회 + branchCode 필터 가능, "
                    + "지점(BRANCH_*)은 서버가 자기 지점으로 강제 한정한다. "
                    + "기간(updatedAt 기준)은 기본 90일, 최대 365일. DRAFT도 updatedAt 기준으로 포함된다. "
                    + "정렬은 최신순(updatedAt DESC)으로 서버에서 고정되며, 클라이언트의 sort 파라미터는 무시된다.")
    @GetMapping("/api/sales-orders")
    public ResponseEntity<PageResponse<SalesOrderListResponse>> getSalesOrders(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @ParameterObject SalesOrderSearchCondition condition,
            @ParameterObject @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(salesOrderService.getSalesOrders(userSub, condition, pageable));
    }

    @Operation(
            summary = "SalesOrderLine 목록 조회(테스트용)",
            description = "발주 요청 라인 전체를 오프셋 페이지네이션으로 조회한다. (디버그/임시 엔드포인트)")
    @GetMapping("/salesorderlines")
    public ResponseEntity<PageResponse<SalesOrderLineResponse>> getSalesOrderLineList(
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(salesOrderLineService.getSalesOrderLineList(pageable));
    }

    // TODO: Security 설정 완료 후 @AuthenticationPrincipal Jwt jwt 로 교체, userSub = jwt.getSubject()

    @Operation(
            summary = "새 발주 요청 등록 폼 조회 [지점]",
            description = "발주 등록 폼 진입 시 요청자(지점 사용자)의 소속 창고(코드·이름)를 서버가 결정해 반환한다. ")
    @GetMapping("/api/sales-orders/form")
    public ResponseEntity<SalesOrderFormResponse> getCreateForm(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub) {

        return ResponseEntity.ok(salesOrderService.getCreateForm(userSub));
    }

    @Operation(
            summary = "발주 폼 아이템 선택 시 부품·재고 조회 [지점]",
            description = "발주 등록/수정(DRAFT) 폼에서 아이템 1건을 선택했을 때 호출한다. "
                    + "선택한 부품 정보(부품명·SKU·단위)는 Item에서, 요청자 소속 창고 기준 재고(현재고·안전재고)는 Inventory에서 조회해 합쳐 반환한다. "
                    + "warehouseCode는 요청자 소속 창고와 일치해야 하며(불일치 403), 선택한 sku가 Item에 없으면 422.")
    @GetMapping("/api/sales-orders/form/items/{sku}")
    public ResponseEntity<OrderItemStockResponse> getFormItemStock(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "선택한 부품 SKU (예: ENG-OIL-5W30-1L)", required = true)
            @PathVariable String sku,
            @Parameter(description = "요청자 소속 창고 코드. 소속 창고와 일치해야 한다.", required = true)
            @RequestParam String warehouseCode) {

        return ResponseEntity.ok(salesOrderService.getFormItemStock(userSub, sku, warehouseCode));
    }

    @Operation(
            summary = "발주 요청 임시저장(DRAFT 생성) [지점]",
            description = "지점 사용자(BRANCH_*)가 발주 요청을 DRAFT로 생성한다. 발주 라인은 최대 50개까지 가능하다.")
    @PostMapping("/api/sales-orders")
    public ResponseEntity<SalesOrderResponse> createSalesOrder(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @RequestBody @Valid SalesOrderCreateRequest request) {

        SalesOrderResponse response = salesOrderService.createSalesOrder(userSub, request);
        return ResponseEntity
                .created(URI.create("/api/sales-orders/" + response.soNumber()))
                .body(response);
    }

    @Operation(
            summary = "발주 요청 임시저장 수정(DRAFT) [지점]",
            description = "지점 사용자가 본인 소속 창고의 DRAFT 발주 요청을 수정한다. 라인은 요청값으로 전체 교체되며, "
                    + "기존에 있던 SKU는 스냅샷을 재사용하고 새로 추가된 SKU만 부품을 조회해 스냅샷을 채운다. "
                    + "DRAFT 상태인 발주만 수정할 수 있다. 발주 라인은 최대 50개까지 가능하다.")
    @PutMapping("/api/sales-orders/{soNumber}")
    public ResponseEntity<SalesOrderResponse> updateDraft(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber,
            @RequestBody @Valid SalesOrderCreateRequest request) {

        return ResponseEntity.ok(salesOrderService.updateDraft(userSub, soNumber, request));
    }

    @Operation(
            summary = "발주 요청 상세 조회 [본사/지점 공통]",
            description = "로그인 사용자가 발주 요청 1건을 상세 조회한다. "
                    + "본사(ADMIN·HQ_*)는 전체, 지점(BRANCH_*)은 자기 소속 창고의 발주만 조회 가능. "
                    + "includeStock=true(기본)면 라인별 재고(stock)를 Inventory에서 조회해 채우고, "
                    + "false면 Inventory를 호출하지 않고 각 라인의 stock을 null로 반환한다.")
    @GetMapping("/api/sales-orders/{soNumber}")
    public ResponseEntity<SalesOrderDetailResponse> getSalesOrderDetail(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber,
            @Parameter(description = "라인별 재고 포함 여부. false면 Inventory 미조회·stock=null (기본 true)")
            @RequestParam(defaultValue = "true") boolean includeStock) {

        return ResponseEntity.ok(salesOrderService.getSalesOrderDetail(userSub, soNumber, includeStock));
    }

    @Operation(
            summary = "발주 승인용 가용성 점검 [본사]",
            description = "본사(ADMIN·HQ_MANAGER)가 발주 승인 전, 선택한 출고 후보 창고(warehouseCode)가 라인별 요청 수량을 "
                    + "가용재고로 충족하는지 sku별로 판정하고 발주서 전체 부족을 집계한다. "
                    + "판정 기준은 현재고가 아니라 가용재고(현재고−예약)이며, 재고행 없는 sku는 가용 0으로 정규화한다. "
                    + "창고가 없거나 비활성이면 422. 조회라 멱등키 불필요.")
    @GetMapping("/api/sales-orders/{soNumber}/availability")
    public ResponseEntity<SalesOrderAvailabilityResponse> checkAvailability(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber,
            @Parameter(description = "점검할 출고 후보 창고 코드 (예: WH-HQ-001)", required = true)
            @RequestParam String warehouseCode) {

        return ResponseEntity.ok(salesOrderService.checkAvailability(userSub, soNumber, warehouseCode));
    }

    @Operation(
            summary = "DRAFT 발주 요청 삭제 [지점]",
            description = "지점 사용자(BRANCH_*)가 본인 소속 창고의 DRAFT 발주 요청을 삭제한다. "
                    + "연관된 SalesOrderLine도 함께 삭제된다. DRAFT가 아니면 삭제할 수 없다. 성공 시 204.")
    @DeleteMapping("/api/sales-orders/{soNumber}")
    public ResponseEntity<Void> deleteDraft(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber) {

        salesOrderService.deleteDraft(userSub, soNumber);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "발주 요청 제출(DRAFT → REQUESTED) [지점]",
            description = "지점 매니저(BRANCH_MANAGER)가 본인 소속 창고의 DRAFT를 제출한다. ")
    @PatchMapping("/api/sales-orders/{soNumber}/submit")
    public ResponseEntity<SalesOrderResponse> submitSalesOrder(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber) {

        return ResponseEntity.ok(salesOrderService.submitSalesOrder(userSub, soNumber));
    }

    @Operation(
            summary = "발주 요청 취소(REQUESTED → CANCELED) [지점]",
            description = "지점 매니저(BRANCH_MANAGER)가 본인 소속 창고의 REQUESTED 발주를 취소한다. "
                    + "상태를 CANCELED로 전이하며 canceled* 스냅샷을 기록한다.")
    @PatchMapping("/api/sales-orders/{soNumber}/cancel")
    public ResponseEntity<SalesOrderResponse> cancelSalesOrder(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber) {

        return ResponseEntity.ok(salesOrderService.cancelSalesOrder(userSub, soNumber));
    }

    @Operation(
            summary = "발주 요청 승인(REQUESTED → SHIPPED) [본사]",
            description = "본사(ADMIN·HQ_MANAGER)가 발주 요청을 승인한다. 승인과 동시에 출고로 처리된다. "
                    + "출고 창고(toWarehouse)의 재고가 라인별 수량만큼 충분한지 검증한 뒤 Inventory에 출고 처리(재고 차감)를 요청하고, "
                    + "성공하면 상태를 SHIPPED로 전이하며 approved*·shippedAt·출고 창고 스냅샷을 기록한다. "
                    + "재고 부족 시 422를 반환한다.")
    @PatchMapping("/api/sales-orders/{soNumber}/approve")
    public ResponseEntity<SalesOrderResponse> approveSalesOrder(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "재시도 멱등키(작업 1건당 UUIDv4, 재시도 시 동일 키 재사용). 위험 명령이라 필수.", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber,
            @RequestBody @Valid SalesOrderApproveRequest request) {

        return ResponseEntity.ok(salesOrderService.approveSalesOrder(userSub, soNumber, request, idempotencyKey));
    }

    @Operation(
            summary = "발주 요청 거절(REQUESTED → REJECTED) [본사]",
            description = "본사(ADMIN·HQ_MANAGER)가 발주 요청을 거절한다(승인의 반대). "
                    + "상태를 REJECTED로 전이하며 rejected* 스냅샷을 기록한다.")
    @PatchMapping("/api/sales-orders/{soNumber}/reject")
    public ResponseEntity<SalesOrderResponse> rejectSalesOrder(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber,
            @RequestBody @Valid SalesOrderRejectRequest request) {

        return ResponseEntity.ok(salesOrderService.rejectSalesOrder(userSub, soNumber, request));
    }

    @Operation(
            summary = "입고 등록(SHIPPED → DELIVERED) [지점]",
            description = "지점 사용자(BRANCH_*)가 본인 소속 창고의 SHIPPED 발주를 입고 등록한다. "
                    + "모든 수량이 빠짐없이 도착했다고 가정하여 각 라인 fulfilledQuantity를 quantity와 동일하게 채우고, "
                    + "상태를 DELIVERED로 전이하며 received* 스냅샷을 기록한다.")
    @PatchMapping("/api/sales-orders/{soNumber}/deliver")
    public ResponseEntity<SalesOrderResponse> deliverSalesOrder(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "재시도 멱등키(작업 1건당 UUIDv4, 재시도 시 동일 키 재사용). 위험 명령이라 필수.", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber) {

        return ResponseEntity.ok(salesOrderService.deliverSalesOrder(userSub, soNumber, idempotencyKey));
    }

    @Operation(
            summary = "본사 발주 KPI 조회 [본사]",
            description = "본사(ADMIN·HQ_*) 화면 상단 발주 KPI 2종을 전 지점 전역 집계해 반환한다. "
                    + "totalActiveCount=활성 발주 수(DRAFT·CANCELED·REJECTED 제외), pendingApprovalCount=승인 대기 수(REQUESTED).")
    @GetMapping("/api/sales-orders/kpis/hq")
    public ResponseEntity<HqSalesOrderKpiResponse> getHqKpis(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub) {

        return ResponseEntity.ok(salesOrderService.getHqKpis(userSub));
    }

    @Operation(
            summary = "지점 발주 KPI 조회 [지점]",
            description = "지점(BRANCH_*) 화면 상단 발주 KPI 3종을 자기 소속 창고 발주만 집계해 반환한다. "
                    + "totalActiveCount=전체 발주 수(CANCELED·REJECTED 제외, DRAFT 포함), "
                    + "pendingApprovalCount=승인 대기 수(REQUESTED), pendingArrivalCount=도착 대기 수(SHIPPED).")
    @GetMapping("/api/sales-orders/kpis/branches")
    public ResponseEntity<BranchSalesOrderKpiResponse> getBranchKpis(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub) {

        return ResponseEntity.ok(salesOrderService.getBranchKpis(userSub));
    }
}
