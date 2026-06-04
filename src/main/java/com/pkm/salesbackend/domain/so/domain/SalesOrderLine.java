package com.pkm.salesbackend.domain.so.domain;

import com.pkm.salesbackend.global.common.BaseTime;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "sales_order_line",
    uniqueConstraints = @UniqueConstraint(columnNames = {"so_number", "line_no"})
)
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class SalesOrderLine extends BaseTime {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String soNumber;

    @Column(nullable = false)
    private Long lineNo;

    @Column(nullable = false)
    private String sku;

    @Column(nullable = false)
    private String nameSnapshot;

    @Column(nullable = false)
    private Integer unitPriceSnapshot;

//    @Column(nullable = false)
    private String unitSnapshot;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    @Builder.Default
    private Integer fulfilledQuantity = 0;
}
