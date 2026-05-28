package com.pkm.salesbackend.domain.salesorder.service;

import com.pkm.salesbackend.domain.salesorder.repository.SalesOrderRepository;
import com.pkm.salesbackend.domain.salesorder.domain.SalesOrder;
import com.pkm.salesbackend.domain.salesorder.dto.SalesOrderRequest;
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

//    @Override
//    public SalesOrderResponse createSalesOrder(SalesOrderRequest salesOrderRequest){
//        SalesOrder requestOrder = SalesOrder.builder()
//                .soNumber(salesOrderRequest.soNumber())
//                .fromWarehouseCode(salesOrderRequest.fromWarehouseCode())
//                .toWarehouseCode(salesOrderRequest.toWarehouseCode())
//                .status(salesOrderRequest.status())
//                .requestedAt(salesOrderRequest.requestedAt())
//                .requestedBy(salesOrderRequest.requestedBy())
//                .totalAmount(salesOrderRequest.totalAmount())
//                .urgency(salesOrderRequest.urgency())
//                .build();
//
//        SalesOrder savedOrder = salesOrderRepository.save(requestOrder);
//
//        return SalesOrderResponse.builder()
//                .id(requestOrder.getId())
//                .soNumber(requestOrder.getSoNumber())
//                .fromWarehouseCode(requestOrder.getFromWarehouseCode())
//                .toWarehouseCode(requestOrder.getToWarehouseCode())
//                .status(requestOrder.getStatus())
//                .requestedAt(requestOrder.getRequestedAt())
//                .requestedBy(requestOrder.getRequestedBy())
//                .totalAmount(requestOrder.getTotalAmount())
//                .urgency(requestOrder.getUrgency())
//                .build();
//    }

    @Override
    public List<SalesOrderResponse> getSalesOrderList(){
        List<SalesOrder> orderList = salesOrderRepository.findAll();

        return orderList.stream()
                .map(SalesOrderResponse::from)
                .toList();
    }
}
