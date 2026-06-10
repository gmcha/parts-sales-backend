package com.pkm.salesbackend.domain.so.controller;

import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.service.SalesOrderLineService;
import com.pkm.salesbackend.domain.so.service.SalesOrderService;
import com.pkm.salesbackend.global.common.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequiredArgsConstructor
public class SalesOrderController {

    private final SalesOrderService salesOrderService;
    private final SalesOrderLineService salesOrderLineService;

    @GetMapping("/salesorders")
    public ResponseEntity<PageResponse<SalesOrderResponse>> getSalesOrderList(
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(salesOrderService.getSalesOrderList(pageable));
    }

    @GetMapping("/salesorderlines")
    public ResponseEntity<PageResponse<SalesOrderLineResponse>> getSalesOrderLineList(
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(salesOrderLineService.getSalesOrderLineList(pageable));
    }

    // TODO: Security 설정 완료 후 @AuthenticationPrincipal Jwt jwt 로 교체, userSub = jwt.getSubject()

    @GetMapping("/api/sales-orders/form")
    public ResponseEntity<SalesOrderFormResponse> getCreateForm(
            @RequestHeader("X-User-Sub") String userSub) {

        return ResponseEntity.ok(salesOrderService.getCreateForm(userSub));
    }

    @PostMapping("/api/sales-orders")
    public ResponseEntity<SalesOrderResponse> createSalesOrder(
            @RequestHeader("X-User-Sub") String userSub,
            @RequestBody @Valid SalesOrderCreateRequest request) {

        SalesOrderResponse response = salesOrderService.createSalesOrder(userSub, request);
        return ResponseEntity
                .created(URI.create("/api/sales-orders/" + response.soNumber()))
                .body(response);
    }

    @GetMapping("/api/sales-orders/{soNumber}")
    public ResponseEntity<SalesOrderDetailResponse> getSalesOrderDetail(
            @RequestHeader("X-User-Sub") String userSub,
            @PathVariable String soNumber) {

        return ResponseEntity.ok(salesOrderService.getSalesOrderDetail(userSub, soNumber));
    }

    @PatchMapping("/api/sales-orders/{soNumber}/submit")
    public ResponseEntity<SalesOrderResponse> submitSalesOrder(
            @RequestHeader("X-User-Sub") String userSub,
            @PathVariable String soNumber) {

        return ResponseEntity.ok(salesOrderService.submitSalesOrder(userSub, soNumber));
    }
}
