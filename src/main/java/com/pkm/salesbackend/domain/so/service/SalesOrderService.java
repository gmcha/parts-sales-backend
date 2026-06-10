package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.global.common.PageResponse;
import org.springframework.data.domain.Pageable;

public interface SalesOrderService {
    PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable);

    SalesOrderFormResponse getCreateForm(String userSub);

    SalesOrderDetailResponse getSalesOrderDetail(String userSub, String soNumber);

    SalesOrderResponse createSalesOrder(String userSub, SalesOrderCreateRequest request);

    SalesOrderResponse submitSalesOrder(String userSub, String soNumber);
}
