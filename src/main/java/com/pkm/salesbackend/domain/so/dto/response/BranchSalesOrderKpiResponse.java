package com.pkm.salesbackend.domain.so.dto.response;

/**
 * 지점(Branch) 화면 발주 KPI 5종 — 자기 소속 창고 발주만 집계.
 * <ul>
 *   <li>{@code totalActiveCount} — 전체 발주 수. CANCELED·REJECTED만 제외(본사와 달리 DRAFT는 포함).</li>
 *   <li>{@code pendingBranchApprovalCount} — 지점 승인 대기 수(DRAFT) — 아직 제출(REQUESTED) 전 작성 단계.</li>
 *   <li>{@code pendingHqApprovalCount} — 본사 승인 대기 수(REQUESTED).</li>
 *   <li>{@code pendingArrivalCount} — 도착 대기 수(SHIPPED) — 출고됐으나 아직 입고 등록 전.</li>
 *   <li>{@code recentReceivedCount} — 최근 7일 입고 수. receivedAt이 (현재시각 − 7일) 이후인 DELIVERED 발주.</li>
 * </ul>
 */
public record BranchSalesOrderKpiResponse(
        long totalActiveCount,
        long pendingBranchApprovalCount,
        long pendingHqApprovalCount,
        long pendingArrivalCount,
        long recentReceivedCount
) {}
