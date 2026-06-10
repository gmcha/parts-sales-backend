package com.pkm.salesbackend.domain.so.repository;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long>,
        JpaSpecificationExecutor<SalesOrder> {

    @Query("SELECT so.soNumber FROM SalesOrder so WHERE so.soNumber LIKE :prefix% ORDER BY so.soNumber DESC LIMIT 1")
    Optional<String> findLatestSoNumberByPrefix(@Param("prefix") String prefix);

    Optional<SalesOrder> findBySoNumber(String soNumber);
}
