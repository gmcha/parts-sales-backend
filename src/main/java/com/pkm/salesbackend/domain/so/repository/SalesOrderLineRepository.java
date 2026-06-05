package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.domain.SalesOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalesOrderLineRepository extends JpaRepository<SalesOrderLine, Long> {
    List<SalesOrderLine> findBySoNumber(String soNumber);
}
