package com.pkm.salesbackend.infrastructure.inventory.service;

import com.pkm.salesbackend.domain.so.service.SalesInventoryClient;
import com.pkm.salesbackend.infrastructure.inventory.dto.InboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.OutboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockStatus;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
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

    // key = "warehouseCode|sku". 행이 없는 조합 = 해당 창고에 재고 없음.
    private static final Map<String, StockInfo> FAKE_STOCKS = buildStocks();

    private static Map<String, StockInfo> buildStocks() {
        Map<String, StockInfo> m = new LinkedHashMap<>();
        // WH-HQ-001 (본사 중앙창고)
        put(m, "WH-HQ-001", "ENG-OIL-5W30-1L",   245, 100);
        put(m, "WH-HQ-001", "ENG-OIL-5W30-4L",   120, 30);
        put(m, "WH-HQ-001", "ENG-OIL-0W20-4L",    55, 20);
        put(m, "WH-HQ-001", "MIS-OIL-ATF-4L",     35, 18);
        put(m, "WH-HQ-001", "GEAR-OIL-75W90-1L",  22, 15);
        put(m, "WH-HQ-001", "OIL-FLT-001",       432, 80);
        put(m, "WH-HQ-001", "AIR-FLT-002",       285, 60);
        put(m, "WH-HQ-001", "CAB-FLT-003",       190, 45);
        put(m, "WH-HQ-001", "FUEL-FLT-004",       95, 30);
        put(m, "WH-HQ-001", "SPK-PLG-IRD-04",     18, 20);
        put(m, "WH-HQ-001", "SPK-PLG-PLT-04",     42, 15);
        put(m, "WH-HQ-001", "IGN-COIL-V6-01",     28, 12);
        put(m, "WH-HQ-001", "PLG-CBL-SET-01",     35, 18);
        put(m, "WH-HQ-001", "BRK-PAD-FR-001",     18, 25);
        put(m, "WH-HQ-001", "BRK-PAD-RR-001",     65, 25);
        put(m, "WH-HQ-001", "BRK-DSC-FR-001",     22, 10);
        put(m, "WH-HQ-001", "BRK-DSC-RR-001",     18, 10);
        put(m, "WH-HQ-001", "BRK-CAL-FR-001",     14,  6);
        put(m, "WH-HQ-001", "BRK-FLU-DOT4-1L",    88, 35);
        put(m, "WH-HQ-001", "CLT-DSK-MED-01",     24, 10);
        put(m, "WH-HQ-001", "CLT-CVR-MED-01",     17,  8);
        put(m, "WH-HQ-001", "TIM-BLT-V6-02",      32, 15);
        put(m, "WH-HQ-001", "CV-JNT-FR-01",       11,  8);
        put(m, "WH-HQ-001", "DRV-SHF-RR-01",       8,  6);
        put(m, "WH-HQ-001", "SHK-ABS-FR-11",      18, 12);
        put(m, "WH-HQ-001", "SHK-ABS-RR-11",      22, 12);
        put(m, "WH-HQ-001", "SPR-COL-FR-01",      14, 10);
        put(m, "WH-HQ-001", "TIE-ROD-LH-01",      25, 15);
        put(m, "WH-HQ-001", "STB-LNK-FR-01",      28, 18);
        put(m, "WH-HQ-001", "BAT-12V-60",         22, 15);
        put(m, "WH-HQ-001", "BAT-12V-80",         16, 12);
        put(m, "WH-HQ-001", "HLT-LED-LH-01",      12,  8);
        put(m, "WH-HQ-001", "TLT-LED-LH-01",      14, 10);
        put(m, "WH-HQ-001", "RLY-12V-30A-01",      0, 30);
        put(m, "WH-HQ-001", "O2-SNS-UP-01",       25, 15);
        put(m, "WH-HQ-001", "WPR-BLD-24",        120, 40);
        put(m, "WH-HQ-001", "WPR-BLD-20",          0, 35);
        put(m, "WH-HQ-001", "TIR-205-55-16",      28, 20);
        put(m, "WH-HQ-001", "TIR-225-45-17",      22, 15);
        put(m, "WH-HQ-001", "WSH-FLU-2L",        100, 10);
        // WH-HQ-002 (판교 물류센터)
        put(m, "WH-HQ-002", "ENG-OIL-5W30-1L",    80, 30);
        put(m, "WH-HQ-002", "ENG-OIL-5W30-4L",    35, 20);
        put(m, "WH-HQ-002", "OIL-FLT-001",       150, 50);
        put(m, "WH-HQ-002", "AIR-FLT-002",        80, 40);
        put(m, "WH-HQ-002", "WPR-BLD-24",         35, 25);
        // WH-BR-001 (강남 1지점)
        put(m, "WH-BR-001", "OIL-FLT-001",        45, 25);
        put(m, "WH-BR-001", "AIR-FLT-002",        28, 20);
        put(m, "WH-BR-001", "BRK-PAD-FR-001",      8, 10);
        put(m, "WH-BR-001", "BRK-PAD-RR-001",     12, 10);
        put(m, "WH-BR-001", "BRK-FLU-DOT4-1L",    22, 15);
        put(m, "WH-BR-001", "BAT-12V-60",          5,  8);
        put(m, "WH-BR-001", "WPR-BLD-24",         18, 15);
        put(m, "WH-BR-001", "WSH-FLU-2L",         40, 5);
        put(m, "WH-BR-001", "ENG-OIL-5W30-1L",     100, 100);
        return m;
    }

    private static void put(Map<String, StockInfo> m, String warehouseCode, String sku,
                            int currentStock, int safetyStock) {
        m.put(warehouseCode + "|" + sku, stockInfo(sku, currentStock, safetyStock));
    }

    // data.sql 초기 시드는 reserved=0 (available = current). 가용·상태는 Inventory의
    // generated column 규칙(가용 ≤ 0 → NONE, 가용 < 안전재고 → SHORTAGE, 그 외 NORMAL)을 그대로 계산해 채운다.
    private static StockInfo stockInfo(String sku, int currentStock, int safetyStock) {
        int reserved = 0;
        int availableStock = currentStock - reserved;
        StockStatus status = status(availableStock, safetyStock);
        return new StockInfo(sku, currentStock, availableStock, safetyStock, status);
    }

    // Inventory generated column과 동일한 분기: 가용 ≤ 0 → NONE(품절), 가용 < 안전재고 → SHORTAGE, 그 외 NORMAL.
    private static StockStatus status(int availableStock, int safetyStock) {
        if (availableStock <= 0) return StockStatus.NONE;
        if (availableStock < safetyStock) return StockStatus.SHORTAGE;
        return StockStatus.NORMAL;
    }

    @Override
    public Optional<WarehouseInfo> findWarehouseByCode(String code) {
        return Optional.ofNullable(FAKE_WAREHOUSES.get(code));
    }

    @Override
    public void requestOutbound(OutboundCommand command) {
        // 계약 강제: command·항목 not null, items not empty. (실제 Inventory의 @Valid 검증을 흉내)
        Objects.requireNonNull(command, "command must not be null");
        Objects.requireNonNull(command.warehouseCode(), "warehouseCode must not be null");
        Objects.requireNonNull(command.soNumber(), "soNumber must not be null");
        if (command.items() == null || command.items().isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        // Mock은 재고를 실제로 차감하지 않고 204(성공)를 흉내 낸다
        // (실연동 시 RestClient로 StockOutboundRequest를 POST하고 204를 기대.)
    }

    @Override
    public void requestInbound(InboundCommand command) {
        // 계약 강제: command·항목 not null, items not empty. (실제 Inventory의 @Valid 검증을 흉내)
        Objects.requireNonNull(command, "command must not be null");
        Objects.requireNonNull(command.warehouseCode(), "warehouseCode must not be null");
        Objects.requireNonNull(command.soNumber(), "soNumber must not be null");
        if (command.items() == null || command.items().isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        // Mock은 재고를 실제로 증가시키지 않고 204(성공)를 흉내 낸다.
        // (실연동 시 RestClient로 StockBranchInboundRequest를 POST하고 204를 기대.)
    }

    @Override
    public Map<String, StockInfo> findStocks(String warehouseCode, Collection<String> skus) {
        // 계약 강제: warehouseCode·skus not null, skus not empty, 각 sku not null
        Objects.requireNonNull(warehouseCode, "warehouseCode must not be null");
        Objects.requireNonNull(skus, "skus must not be null");
        if (skus.isEmpty()) {
            throw new IllegalArgumentException("skus must not be empty");
        }

        // 요청한 모든 SKU에 대해 값을 반환. 재고 행이 없으면 0(DEFAULT)으로 채운다 — Stock 컬럼은 NOT NULL.
        Map<String, StockInfo> result = new LinkedHashMap<>();
        for (String sku : skus) {
            Objects.requireNonNull(sku, "skus must not contain null");
            if (result.containsKey(sku)) continue;
            StockInfo stock = FAKE_STOCKS.get(warehouseCode + "|" + sku);
            result.put(sku, stock != null ? stock : StockInfo.empty(sku));
        }
        return result;
    }
}
