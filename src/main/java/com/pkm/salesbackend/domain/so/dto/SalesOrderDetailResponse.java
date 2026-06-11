package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 지점용 발주 요청 상세 조회 응답.
 * totalLineCount·totalItemQuantity는 백엔드가 라인에서 집계해 제공한다.
 */
public record SalesOrderDetailResponse(
        String soNumber,
        String fromWarehouseCode,
        String fromWarehouseName,
        Status status,
        String note,
        int totalLineCount,
        long totalItemQuantity,
        List<Line> lines
) {
    public record Line(
            Long lineNo,
            String sku,
            String nameSnapshot,
            Integer unitPriceSnapshot,
            String unitSnapshot,
            Integer quantity,
            int fulfilledQuantity,
            int currentStock,
            int safetyStock
    ) {
        static Line from(SalesOrderLine e, StockInfo stock) {
            return new Line(
                    e.getLineNo(),
                    e.getSku(),
                    e.getNameSnapshot(),
                    e.getUnitPriceSnapshot(),
                    e.getUnitSnapshot(),
                    e.getQuantity(),
                    e.getFulfilledQuantity() != null ? e.getFulfilledQuantity() : 0,  // 테이블 default 0
                    stock.currentStock(),
                    stock.safetyStock()
            );
        }
    }

    public static SalesOrderDetailResponse of(SalesOrder order, List<SalesOrderLine> lines,
                                              Map<String, StockInfo> stockBySku) {
        long totalItemQuantity = lines.stream()
                .mapToLong(SalesOrderLine::getQuantity)
                .sum();
        List<Line> lineDtos = lines.stream()
                .sorted(Comparator.comparing(SalesOrderLine::getLineNo))
                .map(e -> Line.from(e, stockBySku.get(e.getSku())))
                .toList();

        return new SalesOrderDetailResponse(
                order.getSoNumber(),
                order.getFromWarehouseCode(),
                order.getFromWarehouseName(),
                order.getStatus(),
                order.getNote(),
                lineDtos.size(),
                totalItemQuantity,
                lineDtos
        );
    }
}
