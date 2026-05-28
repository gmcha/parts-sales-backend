package com.pkm.salesbackend.domain.salesorder.service;

import com.pkm.salesbackend.domain.salesorder.repository.SalesOrderRepository;
import com.pkm.salesbackend.domain.salesorder.domain.SalesOrder;
import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SalesOrderServiceImpl implements SalesOrderService{

    private final SalesOrderRepository salesOrderRepository;

    @Override
    public List<SalesOrderResponse> getSalesOrderList(){
        List<SalesOrder> orderList = salesOrderRepository.findAll();

        return orderList.stream()
                .map(SalesOrderResponse::from)
                .toList();
    }
}
