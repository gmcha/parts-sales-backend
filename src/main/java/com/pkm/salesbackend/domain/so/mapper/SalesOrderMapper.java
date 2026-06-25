package com.pkm.salesbackend.domain.so.mapper;

import com.pkm.salesbackend.domain.so.dto.response.OrderItemStockResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderLineRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderLineResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderListResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * SalesOrder 도메인의 엔티티 ↔ DTO 변환을 한곳에 모은 매퍼(팀 컨벤션 §mapper).
 * 변환 책임을 서비스·DTO에서 떼어내 SRP를 지키기 위한 클래스 — Response 변환(toXxx)과
 * 요청→엔티티 변환(toSalesOrder/toSalesOrderLine)을 모두 여기서 담당한다.
 */
@Component
public class SalesOrderMapper {

    // ── 엔티티 → 응답(Response) ─────────────────────────────────

    public SalesOrderResponse toResponse(SalesOrder entity) {
        if (entity == null) return null;
        return SalesOrderResponse.builder()
                .id(entity.getId())
                .version(entity.getVersion())
                .soNumber(entity.getSoNumber())
                .fromWarehouseCode(entity.getFromWarehouseCode())
                .fromWarehouseName(entity.getFromWarehouseName())
                .toWarehouseCode(entity.getToWarehouseCode())
                .toWarehouseName(entity.getToWarehouseName())
                .status(entity.getStatus())
                .draftAt(entity.getDraftAt())
                .draftBy(entity.getDraftBy())
                .draftName(entity.getDraftName())
                .requestedAt(entity.getRequestedAt())
                .requestedBy(entity.getRequestedBy())
                .requestedName(entity.getRequestedName())
                .canceledAt(entity.getCanceledAt())
                .canceledBy(entity.getCanceledBy())
                .canceledName(entity.getCanceledName())
                .approvedAt(entity.getApprovedAt())
                .approvedBy(entity.getApprovedBy())
                .approvedName(entity.getApprovedName())
                .rejectedAt(entity.getRejectedAt())
                .rejectedBy(entity.getRejectedBy())
                .rejectedName(entity.getRejectedName())
                .shippedAt(entity.getShippedAt())
                .receivedAt(entity.getReceivedAt())
                .receivedBy(entity.getReceivedBy())
                .receivedName(entity.getReceivedName())
                .totalAmount(entity.getTotalAmount())
                .note(entity.getNote())
                .rejectCause(entity.getRejectCause())
                .rejectNote(entity.getRejectNote())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public SalesOrderLineResponse toLineResponse(SalesOrderLine entity) {
        if (entity == null) return null;
        return SalesOrderLineResponse.builder()
                .id(entity.getId())
                .salesOrderId(entity.getSalesOrder() != null ? entity.getSalesOrder().getId() : null)
                .soNumber(entity.getSoNumber())
                .lineNo(entity.getLineNo())
                .sku(entity.getSku())
                .nameSnapshot(entity.getNameSnapshot())
                .unitPriceSnapshot(entity.getUnitPriceSnapshot())
                .unitSnapshot(entity.getUnitSnapshot())
                .quantity(entity.getQuantity())
                .fulfilledQuantity(entity.getFulfilledQuantity())
                .lineAmount(entity.getLineAmount())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public SalesOrderListResponse toListResponse(SalesOrder o, long itemCount, long totalQuantity) {
        return new SalesOrderListResponse(
                o.getSoNumber(),
                o.getFromWarehouseCode(),
                o.getFromWarehouseName(),
                o.getRequestedName(),
                o.getRequestedAt(),
                itemCount,
                totalQuantity,
                o.getTotalAmount(),
                o.getStatus()
        );
    }

    /**
     * 발주 상세 응답 — 헤더 + 라인별 재고(stockBySku)를 합쳐 만든다.
     * totalLineCount·totalItemQuantity는 라인에서 집계하며, 라인은 lineNo 오름차순으로 정렬한다.
     */
    public SalesOrderDetailResponse toDetailResponse(SalesOrder order, List<SalesOrderLine> lines,
                                                     Map<String, StockInfo> stockBySku) {
        long totalItemQuantity = lines.stream()
                .mapToLong(SalesOrderLine::getQuantity)
                .sum();
        List<SalesOrderDetailResponse.Line> lineDtos = lines.stream()
                .sorted(Comparator.comparing(SalesOrderLine::getLineNo))
                .map(e -> toDetailLine(e, stockBySku.get(e.getSku())))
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

    /** 상세 응답의 라인 1건 — 재고(stock)가 없으면(includeStock=false 등) stock은 null. */
    private SalesOrderDetailResponse.Line toDetailLine(SalesOrderLine e, StockInfo stock) {
        return new SalesOrderDetailResponse.Line(
                e.getId(),
                e.getSalesOrder() != null ? e.getSalesOrder().getId() : null,
                e.getLineNo(),
                e.getSku(),
                e.getNameSnapshot(),
                e.getUnitPriceSnapshot(),
                e.getUnitSnapshot(),
                e.getQuantity(),
                e.getFulfilledQuantity(),
                e.getLineAmount(),
                stock != null
                        ? new SalesOrderDetailResponse.Line.Stock(
                                stock.currentStock(), stock.availableStock(), stock.safetyStock(), stock.status())
                        : null,
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    public OrderItemStockResponse toOrderItemStockResponse(String warehouseCode, ItemInfo item, StockInfo stock) {
        return new OrderItemStockResponse(
                warehouseCode,
                new OrderItemStockResponse.Item(item.sku(), item.name(), item.unit()),
                new OrderItemStockResponse.Stock(
                        stock.currentStock(), stock.availableStock(), stock.safetyStock(), stock.status())
        );
    }

    // ── 요청(Request) → 엔티티 ──────────────────────────────────

    /**
     * DRAFT 발주 헤더 생성 — 채번한 soNumber와 서버가 결정/조회한 스냅샷(창고·금액·행위자)으로 빌드한다.
     * 상태는 엔티티 기본값(DRAFT)을 따르며, 라인은 호출 측에서 toSalesOrderLine으로 만들어 addLine으로 묶는다.
     */
    public SalesOrder toSalesOrder(String soNumber, String fromWarehouseCode, String fromWarehouseName,
                                   long totalAmount, String note, UserInfo draftUser, OffsetDateTime draftAt) {
        return SalesOrder.builder()
                .soNumber(soNumber)
                .fromWarehouseCode(fromWarehouseCode)
                .fromWarehouseName(fromWarehouseName)
                .totalAmount(totalAmount)
                .note(note)
                .draftAt(draftAt)
                .draftBy(draftUser.employeeNumber())
                .draftName(draftUser.name())
                .build();
    }

    /** 라인 요청 + 부품 스냅샷(ItemInfo)으로 라인 엔티티 생성 — 신규 SKU용(스냅샷을 부품 조회 결과로 채운다). */
    public SalesOrderLine toSalesOrderLine(long lineNo, SalesOrderLineRequest request, ItemInfo item) {
        return toSalesOrderLine(lineNo, request.sku(), request.quantity(),
                item.name(), item.unitPrice(), item.unit());
    }

    /** 명시적 스냅샷으로 라인 엔티티 생성 — DRAFT 수정 시 기존 라인 스냅샷을 재사용하는 경로용. */
    public SalesOrderLine toSalesOrderLine(long lineNo, String sku, int quantity,
                                           String nameSnapshot, int unitPriceSnapshot, String unitSnapshot) {
        SalesOrderLine line = SalesOrderLine.builder()
                .lineNo(lineNo)
                .sku(sku)
                .nameSnapshot(nameSnapshot)
                .unitPriceSnapshot(unitPriceSnapshot)
                .unitSnapshot(unitSnapshot)
                .quantity(quantity)
                .build();
        line.recalculateAmount();   // 단가 스냅샷 × 수량으로 라인 금액 확정
        return line;
    }
}
