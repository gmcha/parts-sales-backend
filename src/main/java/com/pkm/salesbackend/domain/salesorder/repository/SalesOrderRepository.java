package com.pkm.salesbackend.domain.salesorder.repository;

import com.pkm.salesbackend.domain.salesorder.domain.SalesOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {
}
