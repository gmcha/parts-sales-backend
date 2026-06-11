package com.pkm.salesbackend.domain.so.entity;

import com.pkm.salesbackend.domain.so.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "sales_order")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class SalesOrder extends BaseTime {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 낙관적 락 — DRAFT 수정/제출 등 상태 전이가 동시에 일어날 때 lost update를 차단.
    // 커밋 시 버전이 어긋나면 ObjectOptimisticLockingFailureException → 409로 매핑된다.
    @Version
    private Long version;

    @Column(nullable = false, unique = true)
    private String soNumber;

    @Column(nullable = false)
    private String fromWarehouseCode;

//    @Column(nullable = false)
    private String fromWarehouseName;

    private String toWarehouseCode;

    private String toWarehouseName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Status status = Status.DRAFT;

    private OffsetDateTime requestedAt;

    private OffsetDateTime shippedAt;

    private OffsetDateTime deliveredAt;

    private String requestedBy;

    private String requestedName;

    private String approvedBy;

    private String approvedName;

    @Column(nullable = false)
    @Builder.Default
    private Long totalAmount = 0L;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    private RejectCause rejectCause;

    @Column(columnDefinition = "TEXT")
    private String rejectNote;

    /**
     * 라인 등 연관 행만 수정되어 SalesOrder 자신은 변경되지 않은 트랜잭션에서,
     * 목록 정렬·기간 필터(updatedAt 기준)에 반영되도록 updatedAt을 강제 갱신한다.
     */
    public void touch(OffsetDateTime now) {
        markUpdated(now);
    }

    public void applySubmitSnapshot(String warehouseName, long totalAmount) {
        this.fromWarehouseName = warehouseName;
        this.totalAmount = totalAmount;
    }

    /**
     * DRAFT 임시저장 수정 — note·totalAmount(라인 변경분 반영) 갱신.
     * 불변식: DRAFT만 수정 가능. 제출 이후 단계의 주문은 이 경로로 못 바꾼다.
     */
    public void updateDraft(String note, long totalAmount) {
        if (this.status != Status.DRAFT) {
            throw new InvalidSalesOrderException(
                    "DRAFT 상태인 발주 요청만 수정할 수 있습니다: 현재 상태=" + this.status);
        }
        this.note = note;
        this.totalAmount = totalAmount;
    }

    public void submit(String employeeNumber, String name, OffsetDateTime now) {
        // 불변식: DRAFT만 REQUESTED로 전이 가능. 이미 제출/이후 단계의 주문을 되돌리지 못하게 막는다.
        if (this.status != Status.DRAFT) {
            throw new InvalidSalesOrderException(
                    "DRAFT 상태인 발주 요청만 제출할 수 있습니다: 현재 상태=" + this.status);
        }
        this.status = Status.REQUESTED;
        this.requestedBy = employeeNumber;
        this.requestedName = name;
        this.requestedAt = now;
    }
}
