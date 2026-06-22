package com.pkm.salesbackend.domain.dashboard.dto.response;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 지점 대시보드 할 일 카드 응답(DASHBOARD-005). 요청자 소속 지점(창고) 한정.
 *
 * <ul>
 *   <li>{@code updatedAt} — 응답 생성 시각(데이터 기준 시각). 캐시 미도입이라 매 호출 현재 시각.</li>
 *   <li>{@code tab} — 요청한 탭.</li>
 *   <li>{@code totalCount} — 할 일 총 건수 = pendingApprovalCount + delayedArrivalCount.</li>
 *   <li>{@code pendingApprovalCount} — 승인 대기 탭 카운트(REQUESTED).</li>
 *   <li>{@code delayedArrivalCount} — 도착 미확인 탭 카운트(SHIPPED).</li>
 *   <li>{@code items} — 요청 탭의 상위 size건(대기 오래된 순).</li>
 * </ul>
 */
public record BranchTodoListResponse(
        OffsetDateTime updatedAt,
        TodoTab tab,
        long totalCount,
        long pendingApprovalCount,
        long delayedArrivalCount,
        List<Item> items
) {
    /**
     * 할 일 카드 항목 1건.
     *
     * <ul>
     *   <li>{@code requestNo} — 요청번호(soNumber).</li>
     *   <li>{@code branchName} — 지점명(발주 출발 창고명).</li>
     *   <li>{@code itemSummary} — 품목 요약. 라인 1건이면 부품명, 여러 건이면 "첫부품명 외 N건".</li>
     *   <li>{@code quantity} — 발주 전체 수량 합계.</li>
     *   <li>{@code waitLabel} — 대기 표시 "D+n"(현재 날짜와 requested_at/shipped_at의 일수 차).</li>
     *   <li>{@code isDelayed} — 지연 여부. 지연 판정 규칙 미정의로 현재는 항상 false.</li>
     * </ul>
     */
    public record Item(
            String requestNo,
            String branchName,
            String itemSummary,
            long quantity,
            String waitLabel,
            boolean isDelayed
    ) {}
}
