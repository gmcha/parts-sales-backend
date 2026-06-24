package com.pkm.salesbackend.domain.so.dto.response;

/**
 * 본사(HQ) 화면 발주 KPI 3종.
 * <ul>
 *   <li>{@code totalActiveCount} — 활성 발주 수. DRAFT·CANCELED·REJECTED 제외(= REQUESTED·SHIPPED·DELIVERED).</li>
 *   <li>{@code pendingApprovalCount} — 승인 대기 수(REQUESTED). 승인 시 곧바로 SHIPPED로 전이되므로 REQUESTED가 곧 대기 건이다.</li>
 *   <li>{@code recentRejectedCount} — 최근 7일 판매 거절 수. rejectedAt이 (현재시각 − 7일) 이후인 REJECTED 발주.</li>
 * </ul>
 */
public record HqSalesOrderKpiResponse(
        long totalActiveCount,
        long pendingApprovalCount,
        long recentRejectedCount
) {}
