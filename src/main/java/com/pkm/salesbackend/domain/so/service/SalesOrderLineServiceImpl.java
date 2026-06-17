package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.mapper.SalesOrderMapper;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import com.pkm.salesbackend.global.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SalesOrderLineServiceImpl implements SalesOrderLineService {

    private final SalesOrderLineRepository salesOrderLineRepository;
    private final SalesOrderMapper salesOrderMapper;

    @Override
    public PageResponse<SalesOrderLineResponse> getSalesOrderLineList(Pageable pageable) {
        Page<SalesOrderLine> page = salesOrderLineRepository.findAll(pageable);
        return PageResponse.of(page.map(salesOrderMapper::toLineResponse));
    }
}
