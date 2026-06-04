package com.pkm.salesbackend.domain.so.controller;

import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.service.SalesOrderService;
import com.pkm.salesbackend.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
//@RequestMapping("/salesorders")
public class SalesOrderController {
    private final SalesOrderService salesOrderService;

    @GetMapping("/salesorders")
    public ResponseEntity<ApiResponse<List<SalesOrderResponse>>> getSalesOrderList(){
        List<SalesOrderResponse> data = salesOrderService.getSalesOrderList();

        return ResponseEntity.ok(ApiResponse.success("전체 조회 성공", data));
    }
}
