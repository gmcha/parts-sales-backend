package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.dto.response.SalesOrderLineResponse;
import com.pkm.salesbackend.global.common.PageResponse;
import org.springframework.data.domain.Pageable;

public interface SalesOrderLineService {
    PageResponse<SalesOrderLineResponse> getSalesOrderLineList(Pageable pageable);
}
