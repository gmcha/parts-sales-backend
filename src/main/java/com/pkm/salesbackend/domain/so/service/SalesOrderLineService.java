package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.dto.SalesOrderLineResponse;

import java.util.List;

public interface SalesOrderLineService {
    List<SalesOrderLineResponse> getSalesOrderLineList();
}
