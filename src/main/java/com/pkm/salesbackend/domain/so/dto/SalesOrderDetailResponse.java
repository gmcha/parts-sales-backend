package com.pkm.salesbackend.domain.so.dto;

import com.pkm.salesbackend.domain.so.entity.RejectCause;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockStatus;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 발주 요청 상세 조회 응답 — SalesOrder·SalesOrderLine의 모든 컬럼을 반환한다.
 * totalLineCount·totalItemQuantity는 백엔드가 라인에서 집계해 제공한다.
 * 라인별 stock(currentStock·availableStock·safetyStock·status)은 출고 창고 기준 Inventory 조회로 채우며,
 * includeStock=false로 호출하면 Inventory를 조회하지 않고 stock은 null로 반환한다
 * ("재고 0"과 "조회 안 함"을 구분하기 위해 nullable 중첩 객체로 표현).
 */
public record SalesOrderDetailResponse(
        Long id,
        Long version,
        String soNumber,
        String fromWarehouseCode,
        String fromWarehouseName,
        String toWarehouseCode,
        String toWarehouseName,
        Status status,
        OffsetDateTime draftAt,
        String draftBy,
        String draftName,
        OffsetDateTime requestedAt,
        String requestedBy,
        String requestedName,
        OffsetDateTime canceledAt,
        String canceledBy,
        String canceledName,
        OffsetDateTime approvedAt,
        String approvedBy,
        String approvedName,
        OffsetDateTime rejectedAt,
        String rejectedBy,
        String rejectedName,
        OffsetDateTime shippedAt,
        OffsetDateTime receivedAt,
        String receivedBy,
        String receivedName,
        Long totalAmount,
        String note,
        RejectCause rejectCause,
        String rejectNote,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        int totalLineCount,
        long totalItemQuantity,
        List<Line> lines
) {
    public record Line(
            Long id,
            Long salesOrderId,
            Long lineNo,
            String sku,
            String nameSnapshot,
            Integer unitPriceSnapshot,
            String unitSnapshot,
            Integer quantity,
            int fulfilledQuantity,
            Stock stock,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        /**
         * 출고 창고 기준 재고. includeStock=false면 null.
         * availableStock(가용)은 Inventory의 컬럼이 아니라 현재고−예약 계산값이다.
         */
        public record Stock(int currentStock, int availableStock, int safetyStock, StockStatus status) {}

        static Line from(SalesOrderLine e, StockInfo stock) {
            return new Line(
                    e.getId(),
                    e.getSalesOrder() != null ? e.getSalesOrder().getId() : null,
                    e.getLineNo(),
                    e.getSku(),
                    e.getNameSnapshot(),
                    e.getUnitPriceSnapshot(),
                    e.getUnitSnapshot(),
                    e.getQuantity(),
                    e.getFulfilledQuantity(),
                    stock != null
                            ? new Stock(stock.currentStock(), stock.availableStock(), stock.safetyStock(), stock.status())
                            : null,
                    e.getCreatedAt(),
                    e.getUpdatedAt()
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
                order.getId(),
                order.getVersion(),
                order.getSoNumber(),
                order.getFromWarehouseCode(),
                order.getFromWarehouseName(),
                order.getToWarehouseCode(),
                order.getToWarehouseName(),
                order.getStatus(),
                order.getDraftAt(),
                order.getDraftBy(),
                order.getDraftName(),
                order.getRequestedAt(),
                order.getRequestedBy(),
                order.getRequestedName(),
                order.getCanceledAt(),
                order.getCanceledBy(),
                order.getCanceledName(),
                order.getApprovedAt(),
                order.getApprovedBy(),
                order.getApprovedName(),
                order.getRejectedAt(),
                order.getRejectedBy(),
                order.getRejectedName(),
                order.getShippedAt(),
                order.getReceivedAt(),
                order.getReceivedBy(),
                order.getReceivedName(),
                order.getTotalAmount(),
                order.getNote(),
                order.getRejectCause(),
                order.getRejectNote(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                lineDtos.size(),
                totalItemQuantity,
                lineDtos
        );
    }
}
