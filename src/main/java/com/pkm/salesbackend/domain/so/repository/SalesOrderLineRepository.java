package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SalesOrderLineRepository extends JpaRepository<SalesOrderLine, Long> {
    List<SalesOrderLine> findBySoNumber(String soNumber);

    /** 여러 발주의 라인 수·총수량을 soNumber별로 한 번에 집계 (목록 조회 N+1 회피). */
    @Query("""
            SELECT l.soNumber AS soNumber,
                   COUNT(l) AS itemCount,
                   COALESCE(SUM(l.quantity), 0) AS totalQuantity
            FROM SalesOrderLine l
            WHERE l.soNumber IN :soNumbers
            GROUP BY l.soNumber
            """)
    List<SalesOrderLineAggregate> aggregateBySoNumbers(@Param("soNumbers") Collection<String> soNumbers);
}
