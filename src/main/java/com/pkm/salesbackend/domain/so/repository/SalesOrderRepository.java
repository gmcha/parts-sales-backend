package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {

    /**
     * soNumber 채번용 시퀀스 다음값. {@code nextval}은 원자적이라 동시 생성에도 유일값을 보장한다
     * ("최신 번호 읽고 +1" read-then-write의 동시성 중복 버그 제거 — Procurement PO와 동일 방식).
     * 시퀀스 {@code sales_order_no_seq}는 data.sql(DDL)에서 생성한다.
     */
    @Query(value = "SELECT nextval('sales_order_no_seq')", nativeQuery = true)
    Number nextSoNumberSequence();

    Optional<SalesOrder> findBySoNumber(String soNumber);

    /** 특정 상태의 발주 건수. (본사 KPI: 승인 대기=REQUESTED) */
    long countByStatus(Status status);

    /** 지정 상태들을 제외한 발주 건수. (본사 KPI 활성 발주: DRAFT·CANCELED·REJECTED 제외) */
    long countByStatusNotIn(Collection<Status> statuses);

    /** 특정 상태이면서 rejectedAt이 기준 시각 이후인 발주 건수. (본사 KPI: 최근 7일 판매 거절=REJECTED) */
    long countByStatusAndRejectedAtGreaterThanEqual(Status status, OffsetDateTime since);

    /** 특정 창고의 특정 상태이면서 rejectedAt이 기준 시각 이후인 발주 건수. (본사 KPI 지점 스코프: 최근 7일 판매 거절=REJECTED) */
    long countByFromWarehouseCodeAndStatusAndRejectedAtGreaterThanEqual(
            String fromWarehouseCode, Status status, OffsetDateTime since);

    /** 특정 상태이면서 receivedAt이 기준 시각 이후인 발주 건수. (지점 KPI 전체 집계: 최근 7일 입고=DELIVERED) */
    long countByStatusAndReceivedAtGreaterThanEqual(Status status, OffsetDateTime since);

    /** 특정 창고의 특정 상태 발주 건수. (지점 KPI: 승인 대기=REQUESTED, 도착 대기=SHIPPED) */
    long countByFromWarehouseCodeAndStatus(String fromWarehouseCode, Status status);

    /** 특정 창고에서 지정 상태들을 제외한 발주 건수. (지점 KPI 전체: CANCELED·REJECTED 제외, DRAFT 포함) */
    long countByFromWarehouseCodeAndStatusNotIn(String fromWarehouseCode, Collection<Status> statuses);

    /** 특정 창고의 특정 상태이면서 receivedAt이 기준 시각 이후인 발주 건수. (지점 KPI: 최근 7일 입고=DELIVERED) */
    long countByFromWarehouseCodeAndStatusAndReceivedAtGreaterThanEqual(
            String fromWarehouseCode, Status status, OffsetDateTime since);

    /**
     * 특정 창고의 특정 상태 발주를 오프셋 페이지로 조회. 정렬·페이지 크기/번호는 Pageable로 받고,
     * totalElements 계산용 count 쿼리는 Spring Data가 자동 발급한다.
     * (지점 대시보드 할 일: 승인 대기=DRAFT, 도착 미확인=SHIPPED를 최신→오래된 순으로 페이지네이션)
     */
    Page<SalesOrder> findByFromWarehouseCodeAndStatus(
            String fromWarehouseCode, Status status, Pageable pageable);

    /**
     * 전 지점 특정 상태 발주를 오프셋 페이지로 조회. 정렬·페이지 크기/번호는 Pageable로 받고,
     * totalElements 계산용 count 쿼리는 Spring Data가 자동 발급한다.
     * (본사 대시보드 할 일: 지점 승인 대기=REQUESTED를 최신→오래된 순으로 페이지네이션)
     */
    Page<SalesOrder> findByStatus(Status status, Pageable pageable);

    /**
     * 발주 요청 목록 검색.
     *
     * <p>선택 조건은 "파라미터가 null이면 그 조건을 무시"하는 방식으로 처리한다
     * (예: keyword가 null이면 키워드 조건 전체가 항상 참이 되어 빠진 것과 같다).
     * 덕분에 동적 쿼리 빌더(Specification) 없이도 정적 JPQL 하나로 선택 검색을 표현한다.
     *
     * @param keyword          소문자·이스케이프 처리되고 양옆에 %가 붙은 LIKE 패턴(없으면 null)
     * @param statuses         포함할 상태 목록(없으면 null, 빈 리스트 금지—IN 절 오류 유발)
     * @param warehouseCode    출고 창고 코드 한정(없으면 null)
     * @param excludedStatuses 제외할 상태 목록(없으면 null, 빈 리스트 금지) — 본사 조회 시 DRAFT·CANCELED 숨김
     * @param start            updatedAt >= start
     * @param end              updatedAt <  end
     */
    @Query(value = """
            SELECT so FROM SalesOrder so
            WHERE so.updatedAt >= :start
              AND so.updatedAt < :end
              AND (:warehouseCode IS NULL OR so.fromWarehouseCode = :warehouseCode)
              AND (:statuses IS NULL OR so.status IN :statuses)
              AND (:excludedStatuses IS NULL OR so.status NOT IN :excludedStatuses)
              AND (:keyword IS NULL
                   OR LOWER(so.soNumber) LIKE :keyword ESCAPE '\\'
                   OR LOWER(so.fromWarehouseName) LIKE :keyword ESCAPE '\\'
                   OR LOWER(so.fromWarehouseCode) LIKE :keyword ESCAPE '\\'
                   OR EXISTS (SELECT 1 FROM SalesOrderLine l
                              WHERE l.salesOrder = so
                                AND (LOWER(l.sku) LIKE :keyword ESCAPE '\\'
                                     OR LOWER(l.nameSnapshot) LIKE :keyword ESCAPE '\\')))
            """,
            countQuery = """
            SELECT COUNT(so) FROM SalesOrder so
            WHERE so.updatedAt >= :start
              AND so.updatedAt < :end
              AND (:warehouseCode IS NULL OR so.fromWarehouseCode = :warehouseCode)
              AND (:statuses IS NULL OR so.status IN :statuses)
              AND (:excludedStatuses IS NULL OR so.status NOT IN :excludedStatuses)
              AND (:keyword IS NULL
                   OR LOWER(so.soNumber) LIKE :keyword ESCAPE '\\'
                   OR LOWER(so.fromWarehouseName) LIKE :keyword ESCAPE '\\'
                   OR LOWER(so.fromWarehouseCode) LIKE :keyword ESCAPE '\\'
                   OR EXISTS (SELECT 1 FROM SalesOrderLine l
                              WHERE l.salesOrder = so
                                AND (LOWER(l.sku) LIKE :keyword ESCAPE '\\'
                                     OR LOWER(l.nameSnapshot) LIKE :keyword ESCAPE '\\')))
            """)
    Page<SalesOrder> search(
            @Param("keyword") String keyword,
            @Param("statuses") List<Status> statuses,
            @Param("warehouseCode") String warehouseCode,
            @Param("excludedStatuses") List<Status> excludedStatuses,
            @Param("start") OffsetDateTime start,
            @Param("end") OffsetDateTime end,
            Pageable pageable);
}
