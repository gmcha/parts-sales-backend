package com.pkm.salesbackend.domain.so.dto.response;

import java.util.List;

/**
 * 발주 승인용 가용성 점검 응답.
 * 선택한 출고 후보 창고가 발주 라인별 요청 수량을 가용재고로 충족하는지 판정하고, 발주서 전체 부족을 집계한다.
 *
 * <ul>
 *   <li>{@code warehouseCode} — 점검한 창고(요청 echo).</li>
 *   <li>{@code content} — sku별 판정 항목.</li>
 *   <li>{@code summary} — 발주서 전체 부족 집계.</li>
 * </ul>
 *
 * <p>판정은 현재고가 아니라 <b>가용재고(availableStock = 현재고 − 예약)</b> 기준이다.
 * Inventory batch-get이 재고행 없는 sku를 생략하므로 Sales가 availableStock=0으로 정규화해 부족을 계산한다.
 */
public record SalesOrderAvailabilityResponse(
        String warehouseCode,
        List<Line> content,
        Summary summary
) {
    public enum Availability {
        /** 가용재고 ≥ 요청 수량. */
        APPROVABLE,
        /** 가용재고 < 요청 수량. */
        SHORTAGE
    }

    public record Line(
            String sku,
            int requestedQuantity,
            int availableStock,
            Availability availability,
            int shortageQuantity
    ) {}

    public record Summary(
            int shortageLineCount,
            int totalShortageQuantity,
            boolean approvable
    ) {}
}
