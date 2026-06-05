package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;

import java.util.Optional;

public interface SalesInventoryClient {
    Optional<WarehouseInfo> findWarehouseByCode(String code);
}
