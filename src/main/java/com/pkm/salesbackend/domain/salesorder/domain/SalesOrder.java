package com.pkm.salesbackend.domain.salesorder.domain;

import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "sales_order")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalesOrder extends BaseTime {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String soNumber;

    @Column(nullable = false)
    private String fromWarehouseCode;

    @Column(nullable = false)
    private String toWarehouseCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(nullable = false)
    private LocalDateTime requestedAt;

    @Column
    private LocalDateTime approvedAt;

    @Column
    private LocalDateTime shippedAt;

    @Column
    private LocalDateTime deliveredAt;

    @Column(nullable = false)
    private String requestedBy;

    @Column
    private String approvedBy;

    @Column
    private String shippedBy;

    @Column
    private String deliveryCheckedBy;

    @Column(nullable = false)
    @Builder.Default
    private Long totalAmount = 0L; // default 0 반영

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Urgency urgency = Urgency.NORMAL; // default 'NORMAL' 반영

    @Column(columnDefinition = "TEXT")
    private String note;
}
