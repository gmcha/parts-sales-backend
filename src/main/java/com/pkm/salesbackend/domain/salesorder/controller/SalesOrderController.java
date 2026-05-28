package com.pkm.salesbackend.domain.salesorder.controller;

import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderRequest;
import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.salesorder.service.SalesOrderService;
import com.pkm.salesbackend.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/salesorders")
public class SalesOrderController {
    private final SalesOrderService salesOrderService;

    @PostMapping
    public ResponseEntity<ApiResponse<SalesOrderResponse>> createSalesOrder(@RequestBody SalesOrderRequest request) {
        SalesOrderResponse data = salesOrderService.createSalesOrder(request);

        return ResponseEntity.ok(ApiResponse.success("생성 성공", data));
    }
}
