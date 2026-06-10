package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.global.common.PageResponse;
import org.springframework.data.domain.Pageable;

public interface SalesOrderService {
    PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable);

    SalesOrderResponse createSalesOrder(String userSub, SalesOrderCreateRequest request);

    SalesOrderResponse submitSalesOrder(String userSub, String soNumber);
}
