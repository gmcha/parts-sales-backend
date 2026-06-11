package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.entity.Status;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** 발주 요청 목록 조회용 동적 조건 빌더. */
public final class SalesOrderSpecifications {

    private static final char ESCAPE_CHAR = '\\';

    private SalesOrderSpecifications() {}

    /** LIKE 패턴의 특수문자(\, %, _)를 리터럴로 이스케이프. ESCAPE_CHAR와 함께 사용. */
    private static String escapeLike(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    /**
     * @param forcedWarehouseCode 지점 사용자면 강제 창고코드(null 아님), 본사면 null
     * @param branchCodeFilter    본사의 선택적 지점 필터(null 가능). forcedWarehouseCode가 있으면 무시
     * @param startInclusive      updatedAt >= 이 시각
     * @param endExclusive        updatedAt < 이 시각
     */
    public static Specification<SalesOrder> search(
            String keyword,
            List<Status> statuses,
            String forcedWarehouseCode,
            String branchCodeFilter,
            OffsetDateTime startInclusive,
            OffsetDateTime endExclusive,
            List<Status> excludedStatuses) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 기간 — updatedAt 기준. DRAFT(requestedAt 없음)도 updatedAt이 있어 목록에 포함된다.
            predicates.add(cb.greaterThanOrEqualTo(root.get("updatedAt"), startInclusive));
            predicates.add(cb.lessThan(root.get("updatedAt"), endExclusive));

            // 상태 다중 선택
            if (statuses != null && !statuses.isEmpty()) {
                predicates.add(root.get("status").in(statuses));
            }

            // 상태 차단 (본사 조회 — DRAFT·CANCELED) — statuses에 와도 함께 AND되어 제외된다.
            if (excludedStatuses != null && !excludedStatuses.isEmpty()) {
                predicates.add(cb.not(root.get("status").in(excludedStatuses)));
            }

            // 창고 범위 — 지점은 강제, 본사는 선택적 필터
            if (forcedWarehouseCode != null) {
                predicates.add(cb.equal(root.get("fromWarehouseCode"), forcedWarehouseCode));
            } else if (branchCodeFilter != null && !branchCodeFilter.isBlank()) {
                predicates.add(cb.equal(root.get("fromWarehouseCode"), branchCodeFilter));
            }

            // 통합 검색 — 요청번호 / 지점명·코드 / 부품(sku·명, 라인 서브쿼리)
            if (keyword != null && !keyword.isBlank()) {
                // LIKE 특수문자(%, _, 이스케이프 문자 \) 이스케이프 후 ESCAPE 절 적용 — 와일드카드 오인 방지
                String pattern = "%" + escapeLike(keyword.toLowerCase()) + "%";

                Predicate soNumberLike = cb.like(cb.lower(root.get("soNumber")), pattern, ESCAPE_CHAR);
                Predicate whNameLike = cb.like(cb.lower(root.get("fromWarehouseName")), pattern, ESCAPE_CHAR);
                Predicate whCodeLike = cb.like(cb.lower(root.get("fromWarehouseCode")), pattern, ESCAPE_CHAR);

                Subquery<String> sub = query.subquery(String.class);
                var line = sub.from(SalesOrderLine.class);
                sub.select(line.get("soNumber"))
                        .where(cb.and(
                                cb.equal(line.get("soNumber"), root.get("soNumber")),
                                cb.or(
                                        cb.like(cb.lower(line.get("sku")), pattern, ESCAPE_CHAR),
                                        cb.like(cb.lower(line.get("nameSnapshot")), pattern, ESCAPE_CHAR))));
                Predicate partMatch = cb.exists(sub);

                predicates.add(cb.or(soNumberLike, whNameLike, whCodeLike, partMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
