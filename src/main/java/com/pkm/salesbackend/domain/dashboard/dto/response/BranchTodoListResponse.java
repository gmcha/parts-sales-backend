package com.pkm.salesbackend.domain.dashboard.dto.response;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 지점 대시보드 할 일 카드 응답(DASHBOARD-005). 요청자 소속 지점(창고) 한정.
 *
 * <p>요청 탭 목록은 오프셋 페이지네이션(팀 컨벤션 §2.3(b) 마스터 관리 테이블 형태)으로 내려준다 —
 * {@code content} + 메타({@code page}·{@code size}·{@code totalElements}·{@code totalPages}). 탭 배지용
 * 카운트 2종은 페이지와 별개로 항상 함께 준다.
 *
 * <ul>
 *   <li>{@code updatedAt} — 응답 생성 시각(데이터 기준 시각). 캐시 미도입이라 매 호출 현재 시각.</li>
 *   <li>{@code tab} — 요청한 탭.</li>
 *   <li>{@code totalCount} — 할 일 총 건수 = pendingApprovalCount + delayedArrivalCount.</li>
 *   <li>{@code pendingApprovalCount} — 승인 대기 탭 카운트(DRAFT).</li>
 *   <li>{@code delayedArrivalCount} — 도착 미확인 탭 카운트(SHIPPED).</li>
 *   <li>{@code content} — 요청 탭의 현재 페이지 항목(최신→오래된 순).</li>
 *   <li>{@code page} — 현재 페이지 번호(0부터).</li>
 *   <li>{@code size} — 페이지 크기.</li>
 *   <li>{@code totalElements} — 요청 탭 전체 건수(= 탭 카운트와 동일).</li>
 *   <li>{@code totalPages} — 전체 페이지 수.</li>
 * </ul>
 */
public record BranchTodoListResponse(
        OffsetDateTime updatedAt,
        TodoTab tab,
        long totalCount,
        long pendingApprovalCount,
        long delayedArrivalCount,
        List<TodoItem> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}
