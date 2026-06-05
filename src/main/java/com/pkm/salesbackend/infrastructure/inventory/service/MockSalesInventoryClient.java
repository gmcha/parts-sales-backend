package com.pkm.salesbackend.infrastructure.inventory.service;

import com.pkm.salesbackend.domain.so.service.SalesInventoryClient;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
@Profile("mock-inventory")
public class MockSalesInventoryClient implements SalesInventoryClient {

    private static final Map<String, WarehouseInfo> FAKE_WAREHOUSES = Map.of(
            "WH-HQ-001", new WarehouseInfo("WH-HQ-001", "본사 중앙창고",  "HQ",     true),
            "WH-HQ-002", new WarehouseInfo("WH-HQ-002", "판교 물류센터",  "HQ",     true),
            "WH-BR-001", new WarehouseInfo("WH-BR-001", "강남 1지점",     "DEALER", true),
            "WH-BR-002", new WarehouseInfo("WH-BR-002", "분당 1지점",     "DEALER", true),
            "WH-BR-003", new WarehouseInfo("WH-BR-003", "부산 1지점",     "DEALER", true),
            "WH-BR-004", new WarehouseInfo("WH-BR-004", "대구 1지점",     "DEALER", true)
    );

    @Override
    public Optional<WarehouseInfo> findWarehouseByCode(String code) {
        return Optional.ofNullable(FAKE_WAREHOUSES.get(code));
    }
}
