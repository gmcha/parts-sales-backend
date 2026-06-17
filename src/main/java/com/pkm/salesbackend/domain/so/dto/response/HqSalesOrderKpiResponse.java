package com.pkm.salesbackend.domain.so.dto.response;

/**
 * 본사(HQ) 화면 발주 KPI 2종.
 * <ul>
 *   <li>{@code totalActiveCount} — 활성 발주 수. DRAFT·CANCELED·REJECTED 제외(= REQUESTED·SHIPPED·DELIVERED).</li>
 *   <li>{@code pendingApprovalCount} — 승인 대기 수(REQUESTED). 승인 시 곧바로 SHIPPED로 전이되므로 REQUESTED가 곧 대기 건이다.</li>
 * </ul>
 */
public record HqSalesOrderKpiResponse(
        long totalActiveCount,
        long pendingApprovalCount
) {}
