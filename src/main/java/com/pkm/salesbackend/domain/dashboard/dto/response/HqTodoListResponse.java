package com.pkm.salesbackend.domain.dashboard.dto.response;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 본사 대시보드 할 일 카드 응답. 본사 사용자(ADMIN·HQ_*) 한정, 전 지점 전역 집계.
 *
 * <p>지점 승인 대기({@link com.pkm.salesbackend.domain.so.entity.Status#REQUESTED}) 발주를 오프셋
 * 페이지네이션(팀 컨벤션 §2.3(b) 마스터 관리 테이블 형태)으로 내려준다 — {@code content} +
 * 메타({@code page}·{@code size}·{@code totalElements}·{@code totalPages}). 배지용 카운트는 페이지와
 * 별개로 항상 함께 준다.
 *
 * <ul>
 *   <li>{@code updatedAt} — 응답 생성 시각(데이터 기준 시각). 캐시 미도입이라 매 호출 현재 시각.</li>
 *   <li>{@code branchApprovalCount} — 지점 승인 대기 카운트(REQUESTED). 전체 건수(= totalElements)와 동일.</li>
 *   <li>{@code content} — 지점 승인 대기 발주의 현재 페이지 항목(최신→오래된 순).</li>
 *   <li>{@code page} — 현재 페이지 번호(0부터).</li>
 *   <li>{@code size} — 페이지 크기.</li>
 *   <li>{@code totalElements} — 지점 승인 대기 전체 건수.</li>
 *   <li>{@code totalPages} — 전체 페이지 수.</li>
 * </ul>
 */
public record HqTodoListResponse(
        OffsetDateTime updatedAt,
        long branchApprovalCount,
        List<TodoItem> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}
