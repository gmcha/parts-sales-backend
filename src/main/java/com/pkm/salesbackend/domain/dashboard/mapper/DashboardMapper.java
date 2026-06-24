package com.pkm.salesbackend.domain.dashboard.mapper;

import com.pkm.salesbackend.domain.dashboard.dto.response.BranchTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.dto.response.HqTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.dto.response.TodoItem;
import com.pkm.salesbackend.domain.dashboard.dto.response.TodoTab;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.global.config.TimeConfig;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Dashboard 도메인의 엔티티 → 응답 변환 매퍼(팀 컨벤션 §mapper).
 * 발주 헤더(SalesOrder) + 라인 요약(LineSummary)을 합쳐 할 일 카드 응답을 만든다.
 */
@Component
public class DashboardMapper {

    /** soNumber별 라인 요약 — 첫 부품명(첫 행)·라인 수·총수량. 서비스가 라인 프로젝션을 폴딩해 만든다. */
    public record LineSummary(String firstName, int lineCount, long totalQuantity) {}

    public BranchTodoListResponse toBranchTodoListResponse(
            OffsetDateTime now, TodoTab tab,
            long pendingApprovalCount, long delayedArrivalCount,
            Page<SalesOrder> orders, Map<String, LineSummary> summaries) {

        // 대기 기준 시각 — 승인 대기는 draft_at, 도착 미확인은 shipped_at. (해당 상태면 항상 채워져 있음)
        List<TodoItem> content = orders.getContent().stream()
                .map(o -> toItem(o,
                        tab == TodoTab.PENDING_APPROVAL ? o.getDraftAt() : o.getShippedAt(),
                        summaries.get(o.getSoNumber()), now))
                .toList();

        long totalCount = pendingApprovalCount + delayedArrivalCount;
        return new BranchTodoListResponse(
                now, tab, totalCount, pendingApprovalCount, delayedArrivalCount,
                content, orders.getNumber(), orders.getSize(),
                orders.getTotalElements(), orders.getTotalPages());
    }

    public HqTodoListResponse toHqTodoListResponse(
            OffsetDateTime now, long branchApprovalCount,
            Page<SalesOrder> orders, Map<String, LineSummary> summaries) {

        // 대기 기준 시각 — 지점 승인 대기는 requested_at. (REQUESTED면 항상 채워져 있음)
        List<TodoItem> content = orders.getContent().stream()
                .map(o -> toItem(o, o.getRequestedAt(), summaries.get(o.getSoNumber()), now))
                .toList();

        return new HqTodoListResponse(
                now, branchApprovalCount, content,
                orders.getNumber(), orders.getSize(),
                orders.getTotalElements(), orders.getTotalPages());
    }

    private TodoItem toItem(SalesOrder o, OffsetDateTime since, LineSummary summary, OffsetDateTime now) {
        long quantity = summary != null ? summary.totalQuantity() : 0L;
        return new TodoItem(
                o.getSoNumber(),
                o.getFromWarehouseName(),
                itemSummary(summary),
                quantity,
                waitLabel(since, now),
                // 지연 판정 규칙 미정의(미구현) — 항상 false. TODO: SLA 임계 도입 시 일수 기준으로 계산.
                false);
    }

    /** 품목 요약 — 라인 1건이면 부품명, 여러 건이면 "첫부품명 외 N건". 라인이 없으면 null. */
    private String itemSummary(LineSummary summary) {
        if (summary == null || summary.lineCount() == 0) return null;
        if (summary.lineCount() == 1) return summary.firstName();
        return summary.firstName() + " 외 " + (summary.lineCount() - 1) + "건";
    }

    /** 대기 표시 "D+n" — 기준 시각과 현재의 KST 날짜 차(일). 음수(미래)는 0으로 클램프. */
    private String waitLabel(OffsetDateTime since, OffsetDateTime now) {
        if (since == null) return "D+0";
        long days = ChronoUnit.DAYS.between(
                since.atZoneSameInstant(TimeConfig.KST).toLocalDate(),
                now.atZoneSameInstant(TimeConfig.KST).toLocalDate());
        return "D+" + Math.max(days, 0);
    }
}
