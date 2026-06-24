package com.pkm.salesbackend.domain.so.entity;

import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "sales_order_line",
    uniqueConstraints = @UniqueConstraint(columnNames = {"sales_order_id", "line_no"})
)
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class SalesOrderLine extends BaseTime {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // soNumber 삭제

    // SOLine와 연관관계 (id로 연결)
    // 소속 발주 — sales_order_id(FK)로 SalesOrder의 PK를 참조한다.
    // LAZY: 라인을 조회할 때 발주 헤더를 항상 즉시 가져오지 않도록 지연 로딩.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sales_order_id", nullable = false)
    private SalesOrder salesOrder;

    @Column(nullable = false)
    private Long lineNo;

    @Column(nullable = false)
    private String sku;

    private String nameSnapshot;

    private Integer unitPriceSnapshot;

    private String unitSnapshot;

    @Column(nullable = false)
    private int quantity;

    // 충족(입고) 수량 — 생성 시 0, 입고 등록(DELIVERED) 시 quantity로 채워진다. null 없음(원시 int + NOT NULL).
    @Column(nullable = false)
    @Builder.Default
    private int fulfilledQuantity = 0;

    // 라인 금액 — 단가 스냅샷 × 주문 수량. 생성·단가/수량 변경 시 recalculateAmount()로 갱신해 일관성을 유지한다.
    @Column(nullable = false)
    @Builder.Default
    private Long lineAmount = 0L;

    public void applySnapshot(String name, int unitPrice, String unit) {
        this.nameSnapshot = name;
        this.unitPriceSnapshot = unitPrice;
        this.unitSnapshot = unit;
        recalculateAmount();
    }

    /** 라인 금액 재계산 = 단가 스냅샷 × 주문 수량. 단가 미확정(null) 시 0으로 둔다. */
    public void recalculateAmount() {
        this.lineAmount = (long) (unitPriceSnapshot != null ? unitPriceSnapshot : 0) * this.quantity;
    }

    /** 입고 등록 시 전량 도착 가정 — 충족 수량을 주문 수량과 동일하게 채운다. */
    public void fulfillCompletely() {
        this.fulfilledQuantity = this.quantity;
    }

    /** 연관관계 편의 메서드(SalesOrder.addLine)에서 양쪽을 함께 세팅하기 위해 호출한다. */
    void assignSalesOrder(SalesOrder salesOrder) {
        this.salesOrder = salesOrder;
    }

    /** soNumber는 발주 헤더에 위임 — 기존 코드/DTO가 line.getSoNumber()를 그대로 쓸 수 있게 유지. */
    public String getSoNumber() {
        return salesOrder != null ? salesOrder.getSoNumber() : null;
    }
}
