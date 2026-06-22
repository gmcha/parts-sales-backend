package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SalesOrderLineRepository extends JpaRepository<SalesOrderLine, Long> {

    /** 여러 발주의 라인 수·총수량을 soNumber별로 한 번에 집계 (목록 조회 N+1 회피). */
    @Query("""
            SELECT l.salesOrder.soNumber AS soNumber,
                   COUNT(l) AS itemCount,
                   COALESCE(SUM(l.quantity), 0) AS totalQuantity
            FROM SalesOrderLine l
            WHERE l.salesOrder.soNumber IN :soNumbers
            GROUP BY l.salesOrder.soNumber
            """)
    List<SalesOrderLineAggregate> aggregateBySoNumbers(@Param("soNumbers") Collection<String> soNumbers);

    /**
     * 여러 발주의 라인을 (soNumber, lineNo) 순으로 조회 — 대시보드 할 일 카드 요약용.
     * 호출 측에서 soNumber별로 폴딩해 첫 부품명(첫 행)·라인 수·총수량을 만든다.
     */
    @Query("""
            SELECT l.salesOrder.soNumber AS soNumber,
                   l.nameSnapshot AS nameSnapshot,
                   l.quantity AS quantity
            FROM SalesOrderLine l
            WHERE l.salesOrder.soNumber IN :soNumbers
            ORDER BY l.salesOrder.soNumber, l.lineNo
            """)
    List<SalesOrderLineSummaryView> findSummaryViews(@Param("soNumbers") Collection<String> soNumbers);
}
