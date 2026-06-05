package com.pkm.salesbackend.domain.so.domain;

import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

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

    private LocalDateTime requestedAt;

    private LocalDateTime shippedAt;

    private LocalDateTime deliveredAt;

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

    public void submit(String employeeNumber, String name) {
        this.status = Status.REQUESTED;
        this.requestedBy = employeeNumber;
        this.requestedName = name;
        this.requestedAt = java.time.LocalDateTime.now();
    }
}
