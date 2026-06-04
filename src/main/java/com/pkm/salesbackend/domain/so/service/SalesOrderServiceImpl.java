package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.domain.SalesOrder;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.repository.SalesOrderRepository;
import com.pkm.salesbackend.global.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SalesOrderServiceImpl implements SalesOrderService {

    private final SalesOrderRepository salesOrderRepository;

    @Override
    public PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable) {
        Page<SalesOrder> page = salesOrderRepository.findAll(pageable);
        return PageResponse.of(page.map(SalesOrderResponse::from));
    }
}
