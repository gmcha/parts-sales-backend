package com.pkm.salesbackend.domain.salesorder.service;

import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderResponse;

import java.util.List;

public interface SalesOrderService {
    List<SalesOrderResponse> getSalesOrderList();
}
