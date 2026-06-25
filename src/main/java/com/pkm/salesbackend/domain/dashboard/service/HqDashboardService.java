package com.pkm.salesbackend.domain.dashboard.service;

import com.pkm.salesbackend.domain.dashboard.dto.response.HqTodoListResponse;

public interface HqDashboardService {

    /**
     * 본사 대시보드 할 일 목록 조회. 본사 사용자(ADMIN·HQ_*)만.
     * 지점 승인 대기(REQUESTED) 발주를 오프셋 페이지네이션(최신→오래된 순)으로 내려준다.
     *
     * @param warehouseCode 집계 대상 창고 코드 — 없음/공백·ALL(대소문자 무시)이면 전 지점 전역, 특정 코드면 그 창고(fromWarehouseCode) 한정.
     * @param page  페이지 번호 — 0부터, 기본 0. 음수면 400.
     * @param size  페이지 크기 — 기본 7, 1~20. 범위를 벗어나면 400.
     * @param force 캐시 무시 — 캐시를 도입하지 않아 true는 지원하지 않는다(true면 400). 기본 false.
     */
    HqTodoListResponse getHqTodos(String warehouseCode, Integer page, Integer size, Boolean force);
}
