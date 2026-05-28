package com.pkm.salesbackend.domain.salesorder.service;

import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderRequest;
import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderResponse;

import java.util.List;

public interface SalesOrderService {
//    SalesOrderResponse createSalesOrder(SalesOrderRequest salesOrderRequest);

    List<SalesOrderResponse> getSalesOrderList();
}
