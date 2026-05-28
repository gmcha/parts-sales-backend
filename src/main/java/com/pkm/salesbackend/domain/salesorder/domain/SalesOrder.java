package com.pkm.salesbackend.domain.salesorder.domain;

import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigInteger;
import java.time.LocalDateTime;

@Entity
@Table(name = "sales_order")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA 스펙도 만족(상속 가능)시키면서, 외부 패키지에서의 무분별한 new 호출도 완벽히 차단
@AllArgsConstructor // @Builder 사용을 위해 모든 필드를 가지는 생성자 자동 생성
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
    @Builder.Default // 빌더 호출 시 기본값 지정 (누락 시 null 방지)
    private Status status = Status.REQUESTED;

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Column(name = "requested_by")
    private String requestedBy;

    @Column(name = "approved_by")
    private String approvedBy;

    @Column(name = "total_amount", nullable = false)
    @Builder.Default
    private BigInteger totalAmount = BigInteger.ZERO;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String note;
}
