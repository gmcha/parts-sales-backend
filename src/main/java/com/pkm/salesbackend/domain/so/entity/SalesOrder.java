package com.pkm.salesbackend.domain.so.entity;

import com.pkm.salesbackend.domain.so.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(
    name = "sales_order",
    // 조회 성능(R7.3) — 목록·대시보드·KPI의 실제 접근 패턴(필터 컬럼 + updatedAt 최신순 정렬)에 맞춘 복합 인덱스.
    // 스키마는 Hibernate ddl-auto가 관리한다(local=create·prod=update가 인덱스 생성, base=validate는 인덱스 미검사).
    // soNumber는 unique=true로 이미 단일 인덱스가 있어 상세 조회(findBySoNumber)는 별도 인덱스 불필요.
    indexes = {
        // 지점 스코프: 목록 검색(from_warehouse_code 한정 + updatedAt 범위·정렬), 지점 할 일(창고+상태),
        // 지점 KPI(창고+상태) — 선행 컬럼 from_warehouse_code로 좁히고 status·updatedAt로 필터/정렬.
        @Index(name = "idx_so_from_wh_status_updated", columnList = "from_warehouse_code, status, updated_at"),
        // 본사 스코프: 본사 할 일(findByStatus + 최신순), 본사 KPI(countByStatus 계열) — status 등치 + updatedAt 정렬.
        @Index(name = "idx_so_status_updated", columnList = "status, updated_at"),
        // 본사 전체 목록: 창고·상태 필터 없이 updatedAt 범위 스캔 + 최신순 정렬만 하는 기본 조회 경로.
        @Index(name = "idx_so_updated_at", columnList = "updated_at"),
        // 본사 KPI: 최근 7일 판매 거절(status=REJECTED + rejected_at >= cutoff) 집계.
        @Index(name = "idx_so_status_rejected_at", columnList = "status, rejected_at"),
        // 지점 KPI: 최근 7일 입고(status=DELIVERED + received_at >= cutoff) 집계.
        @Index(name = "idx_so_status_received_at", columnList = "status, received_at")
    }
)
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

    // ── 상태 전이 시각·행위자 (audit) — 행위자는 employee_number·name 스냅샷 ──
    // draft: 생성·수정 시점의 로그인 사용자(BRANCH_*)
    @Column(nullable = false)
    private OffsetDateTime draftAt;

    @Column(nullable = false)
    private String draftBy;

    @Column(nullable = false)
    private String draftName;

    // requested: 제출(BRANCH_MANAGER) — DRAFT를 REQUESTED로 전이
    private OffsetDateTime requestedAt;

    private String requestedBy;

    private String requestedName;

    // canceled: 취소(BRANCH_MANAGER)
    private OffsetDateTime canceledAt;

    private String canceledBy;

    private String canceledName;

    // approved: 승인(HQ_MANAGER·ADMIN) — REQUESTED를 SHIPPED로 전이
    private OffsetDateTime approvedAt;

    private String approvedBy;

    private String approvedName;

    // rejected: 반려(HQ_MANAGER·ADMIN)
    private OffsetDateTime rejectedAt;

    private String rejectedBy;

    private String rejectedName;

    // shipped: 출고 — 행위자 없이 시각만 저장
    private OffsetDateTime shippedAt;

    // received: 수령(BRANCH_*) — DELIVERED 처리
    private OffsetDateTime receivedAt;

    private String receivedBy;

    private String receivedName;

    @Column(nullable = false)
    @Builder.Default
    private Long totalAmount = 0L;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    private RejectCause rejectCause;

    @Column(columnDefinition = "TEXT")
    private String rejectNote;

    // SOLine과 연관관계
    // 발주에 속한 라인들 — mappedBy로 SalesOrderLine.salesOrder가 연관관계의 주인임을 명시.
    // cascade=ALL + orphanRemoval: 발주를 저장/삭제하면 라인도 함께, 컬렉션에서 빠진 라인은 DB에서도 삭제된다.
    @OneToMany(mappedBy = "salesOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<SalesOrderLine> lines = new ArrayList<>();

    /** 라인 추가 — 양방향 연관관계의 양쪽(컬렉션 + line.salesOrder)을 함께 세팅한다. */
    public void addLine(SalesOrderLine line) {
        lines.add(line);
        line.assignSalesOrder(this);
    }

    /** 기존 라인 전체 비우기 — orphanRemoval로 DB에서도 삭제된다(임시저장 수정 시 교체용). */
    public void clearLines() {
        lines.clear();
    }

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
    public void updateDraft(String note, long totalAmount, String draftBy, String draftName, OffsetDateTime now) {
        if (this.status != Status.DRAFT) {
            throw new InvalidSalesOrderException(
                    "DRAFT 상태인 발주 요청만 수정할 수 있습니다: 현재 상태=" + this.status);
        }
        this.note = note;
        this.totalAmount = totalAmount;
        // draft 행위자·시각은 마지막으로 수정한 로그인 사용자(BRANCH_*) 기준으로 갱신.
        this.draftBy = draftBy;
        this.draftName = draftName;
        this.draftAt = now;
    }

    /**
     * 발주 요청 승인(=출고). 본사(ADMIN·HQ_MANAGER)가 REQUESTED를 SHIPPED로 전이한다.
     * 승인과 동시에 출고가 일어난다는 전제로 approvedAt·shippedAt을 함께 현시각으로 찍고,
     * 출고 창고(toWarehouse) 스냅샷도 이 시점에 기록한다.
     * <p>불변식: REQUESTED만 승인 가능. (이미 출고/이후 단계의 주문 재승인 방지)
     */
    public void approve(String toWarehouseCode, String toWarehouseName,
                        String approvedBy, String approvedName, OffsetDateTime now) {
        if (this.status != Status.REQUESTED) {
            throw new InvalidSalesOrderException(
                    "REQUESTED 상태인 발주 요청만 승인할 수 있습니다: 현재 상태=" + this.status);
        }
        this.toWarehouseCode = toWarehouseCode;
        this.toWarehouseName = toWarehouseName;
        this.approvedBy = approvedBy;
        this.approvedName = approvedName;
        this.approvedAt = now;
        this.shippedAt = now;       // 승인 == 즉시 출고
        this.status = Status.SHIPPED;
    }

    /**
     * 입고 등록(=수령). 지점 사용자(BRANCH_*)가 SHIPPED를 DELIVERED로 전이한다.
     * 모든 수량이 빠짐없이 도착했다고 가정하므로 전 라인의 fulfilledQuantity를 quantity와 동일하게 채운다.
     * received*는 수령 처리한 로그인 사용자·현시각으로 기록한다.
     * <p>불변식: SHIPPED만 입고 등록 가능.
     */
    public void deliver(String receivedBy, String receivedName, OffsetDateTime now) {
        if (this.status != Status.SHIPPED) {
            throw new InvalidSalesOrderException(
                    "SHIPPED 상태인 발주 요청만 입고 등록할 수 있습니다: 현재 상태=" + this.status);
        }
        this.status = Status.DELIVERED;
        this.receivedBy = receivedBy;
        this.receivedName = receivedName;
        this.receivedAt = now;
        this.lines.forEach(SalesOrderLine::fulfillCompletely);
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

    /**
     * 발주 요청 취소. 지점 매니저(BRANCH_MANAGER)가 REQUESTED를 CANCELED로 전이한다.
     * canceled*는 취소한 로그인 사용자·현시각으로 기록한다.
     * <p>불변식: REQUESTED만 취소 가능. (승인/출고 이후 단계는 취소 불가)
     */
    public void cancel(String employeeNumber, String name, OffsetDateTime now) {
        if (this.status != Status.REQUESTED) {
            throw new InvalidSalesOrderException(
                    "REQUESTED 상태인 발주 요청만 취소할 수 있습니다: 현재 상태=" + this.status);
        }
        this.status = Status.CANCELED;
        this.canceledBy = employeeNumber;
        this.canceledName = name;
        this.canceledAt = now;
    }

    /**
     * 발주 요청 거절(승인의 반대). 본사(ADMIN·HQ_MANAGER)가 REQUESTED를 REJECTED로 전이한다.
     * rejected*는 거절한 로그인 사용자·현시각으로 기록한다.
     * <p>불변식: REQUESTED만 거절 가능.
     */
    public void reject(String employeeNumber, String name,
                       RejectCause rejectCause, String rejectNote, OffsetDateTime now) {
        if (this.status != Status.REQUESTED) {
            throw new InvalidSalesOrderException(
                    "REQUESTED 상태인 발주 요청만 거절할 수 있습니다: 현재 상태=" + this.status);
        }
        // 거절 사유는 필수 — 컨트롤러 검증을 우회하는 직접 호출에서도 사유 없는 REJECTED를 막는다.
        Objects.requireNonNull(rejectCause, "거절 사유(rejectCause)는 필수입니다.");
        this.status = Status.REJECTED;
        this.rejectedBy = employeeNumber;
        this.rejectedName = name;
        this.rejectedAt = now;
        this.rejectCause = rejectCause;
        this.rejectNote = rejectNote;
    }
}
