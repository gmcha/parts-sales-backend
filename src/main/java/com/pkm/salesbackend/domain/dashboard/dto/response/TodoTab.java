package com.pkm.salesbackend.domain.dashboard.dto.response;

import com.pkm.salesbackend.domain.so.entity.Status;

/**
 * 지점 대시보드 할 일 탭 — 각 탭이 집계 대상 발주 상태({@link Status})를 직접 들고 있어 분기를 줄인다.
 * <ul>
 *   <li>{@code PENDING_APPROVAL} — 승인 대기. 본사 승인을 기다리는 {@link Status#REQUESTED} 발주.</li>
 *   <li>{@code DELAYED_ARRIVAL} — 도착 미확인. 출고됐으나 아직 입고 등록 전인 {@link Status#SHIPPED} 발주.</li>
 * </ul>
 */
public enum TodoTab {
    PENDING_APPROVAL(Status.REQUESTED),
    DELAYED_ARRIVAL(Status.SHIPPED);

    private final Status status;

    TodoTab(Status status) {
        this.status = status;
    }

    public Status status() {
        return status;
    }
}
