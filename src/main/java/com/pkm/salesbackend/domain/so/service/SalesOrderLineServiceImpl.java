package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.domain.SalesOrderLine;
import com.pkm.salesbackend.domain.so.dto.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SalesOrderLineServiceImpl implements SalesOrderLineService {

    private final SalesOrderLineRepository salesOrderLineRepository;

    @Override
    public List<SalesOrderLineResponse> getSalesOrderLineList() {
        List<SalesOrderLine> lineList = salesOrderLineRepository.findAll();

        return lineList.stream()
                .map(SalesOrderLineResponse::from)
                .toList();
    }
}
