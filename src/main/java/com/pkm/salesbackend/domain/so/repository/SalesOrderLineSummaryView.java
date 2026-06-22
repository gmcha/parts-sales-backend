package com.pkm.salesbackend.domain.so.repository;

/**
 * soNumber별 라인 요약 프로젝션 (대시보드 할 일 카드용).
 *
 * <p>{@link SalesOrderLineRepository#findSummaryViews}가 라인을 (soNumber, lineNo) 순으로 돌려주므로,
 * 호출 측에서 soNumber별로 폴딩해 첫 부품명(첫 행)·라인 수·총수량을 만든다.
 * 라인 수·총수량만 필요한 목록 조회는 {@link SalesOrderLineAggregate}를 쓴다.
 */
public interface SalesOrderLineSummaryView {
    String getSoNumber();
    String getNameSnapshot();
    int getQuantity();
}
