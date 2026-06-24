package com.pkm.salesbackend.domain.dashboard.service;

import com.pkm.salesbackend.domain.dashboard.mapper.DashboardMapper.LineSummary;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineSummaryView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 대시보드 할 일 카드용 라인 요약 로더 — 지점·본사 대시보드가 공유한다.
 * 한 페이지(≤20건)의 라인을 1쿼리로 모아 soNumber별 요약(첫 부품명·라인 수·총수량)으로 폴딩 — N+1 회피.
 */
@Component
@RequiredArgsConstructor
public class DashboardLineSummaryLoader {

    private final SalesOrderLineRepository salesOrderLineRepository;

    public Map<String, LineSummary> load(List<String> soNumbers) {
        if (soNumbers.isEmpty()) return Map.of();
        Map<String, LineSummary> map = new HashMap<>();
        // 프로젝션은 (soNumber, lineNo) 순 — 각 soNumber의 첫 행이 첫 부품(첫 부품명 유지).
        for (SalesOrderLineSummaryView v : salesOrderLineRepository.findSummaryViews(soNumbers)) {
            map.merge(v.getSoNumber(),
                    new LineSummary(v.getNameSnapshot(), 1, v.getQuantity()),
                    (cur, add) -> new LineSummary(
                            cur.firstName(), cur.lineCount() + 1, cur.totalQuantity() + add.totalQuantity()));
        }
        return map;
    }
}
