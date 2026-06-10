package com.pkm.salesbackend.domain.so.controller;

import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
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
            description = "발주 요청 전체를 오프셋 페이지네이션으로 조회한다. (디버그/임시 엔드포인트)")
    @GetMapping("/salesorders")
    public ResponseEntity<PageResponse<SalesOrderResponse>> getSalesOrderList(
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(salesOrderService.getSalesOrderList(pageable));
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
            summary = "발주 요청 임시저장(DRAFT 생성) [지점]",
            description = "지점 사용자(BRANCH_*)가 발주 요청을 DRAFT로 생성한다. ")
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
            summary = "발주 요청 상세 조회 [지점]",
            description = "지점 사용자가 본인 소속 창고의 발주 요청 1건을 상세 조회한다. ")
    @GetMapping("/api/sales-orders/{soNumber}")
    public ResponseEntity<SalesOrderDetailResponse> getSalesOrderDetail(
            @Parameter(description = "요청자 식별자(JWT sub). 임시로 헤더 전달", required = true)
            @RequestHeader("X-User-Sub") String userSub,
            @Parameter(description = "발주 번호 (예: SO-2026-0123)", required = true)
            @PathVariable String soNumber) {

        return ResponseEntity.ok(salesOrderService.getSalesOrderDetail(userSub, soNumber));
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
}
