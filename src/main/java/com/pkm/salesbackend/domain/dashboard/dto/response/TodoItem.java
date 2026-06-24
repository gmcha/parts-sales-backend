package com.pkm.salesbackend.domain.dashboard.dto.response;

/**
 * 대시보드 할 일 카드 항목 1건 — 지점·본사 할 일 목록이 공유한다.
 *
 * <ul>
 *   <li>{@code requestNo} — 요청번호(soNumber).</li>
 *   <li>{@code branchName} — 지점명(발주 출발 창고명).</li>
 *   <li>{@code itemSummary} — 품목 요약. 라인 1건이면 부품명, 여러 건이면 "첫부품명 외 N건".</li>
 *   <li>{@code quantity} — 발주 전체 수량 합계.</li>
 *   <li>{@code waitLabel} — 대기 표시 "D+n"(현재 날짜와 기준 시각의 일수 차).</li>
 *   <li>{@code isDelayed} — 지연 여부. 지연 판정 규칙 미정의로 현재는 항상 false.</li>
 * </ul>
 */
public record TodoItem(
        String requestNo,
        String branchName,
        String itemSummary,
        long quantity,
        String waitLabel,
        boolean isDelayed
) {}
