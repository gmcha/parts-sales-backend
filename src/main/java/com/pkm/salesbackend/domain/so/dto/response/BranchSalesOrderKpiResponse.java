package com.pkm.salesbackend.domain.so.dto.response;

/**
 * 지점(Branch) 화면 발주 KPI 3종 — 자기 소속 창고 발주만 집계.
 * <ul>
 *   <li>{@code totalActiveCount} — 전체 발주 수. CANCELED·REJECTED만 제외(본사와 달리 DRAFT는 포함).</li>
 *   <li>{@code pendingApprovalCount} — 승인 대기 수(REQUESTED).</li>
 *   <li>{@code pendingArrivalCount} — 도착 대기 수(SHIPPED) — 출고됐으나 아직 입고 등록 전.</li>
 * </ul>
 */
public record BranchSalesOrderKpiResponse(
        long totalActiveCount,
        long pendingApprovalCount,
        long pendingArrivalCount
) {}
