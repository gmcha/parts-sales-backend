package com.pkm.salesbackend.domain.so.controller;

import com.pkm.salesbackend.domain.so.dto.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.service.SalesOrderLineService;
import com.pkm.salesbackend.domain.so.service.SalesOrderService;
import com.pkm.salesbackend.global.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
