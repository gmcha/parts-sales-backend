package com.pkm.salesbackend.domain.so.repository;

/** soNumber별 라인 집계 프로젝션 (목록 조회용). */
public interface SalesOrderLineAggregate {
    String getSoNumber();
    long getItemCount();
    long getTotalQuantity();
}
