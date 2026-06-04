package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.domain.SalesOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {
}
