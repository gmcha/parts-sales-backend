package com.pkm.salesbackend.domain.salesorder.service;

import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderRequest;
import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderResponse;

public interface SalesOrderService {
    SalesOrderResponse createSalesOrder(SalesOrderRequest salesOrderRequest);
}
