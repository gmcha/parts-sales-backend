package com.pkm.salesbackend.domain.dashboard.service;

import com.pkm.salesbackend.domain.dashboard.dto.response.BranchTodoListResponse;

public interface BranchDashboardService {

    /**
     * 지점 대시보드 할 일 목록 조회(DASHBOARD-005). 지점 사용자(BRANCH_*)만, 자기 소속 창고 발주만 집계한다.
     * 요청 탭 목록은 오프셋 페이지네이션(최신→오래된 순)으로 내려준다.
     *
     * @param tab   할 일 탭 — "PENDING_APPROVAL"(기본)·"DELAYED_ARRIVAL". 그 외 값이면 400.
     * @param page  페이지 번호 — 0부터, 기본 0. 음수면 400.
     * @param size  페이지 크기 — 기본 7, 1~20. 범위를 벗어나면 400.
     * @param force 캐시 무시 — 캐시를 도입하지 않아 true는 지원하지 않는다(true면 400). 기본 false.
     */
    BranchTodoListResponse getBranchTodos(String tab, Integer page, Integer size, Boolean force);
}
