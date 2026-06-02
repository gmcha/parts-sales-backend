package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;

import java.util.List;

public interface SalesOrderService {
    List<SalesOrderResponse> getSalesOrderList();
}
