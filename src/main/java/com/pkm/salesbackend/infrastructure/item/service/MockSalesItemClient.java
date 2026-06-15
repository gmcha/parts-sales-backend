package com.pkm.salesbackend.infrastructure.item.service;

import com.pkm.salesbackend.domain.so.service.SalesItemClient;
import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@Profile("mock-item")
public class MockSalesItemClient implements SalesItemClient {

    private static final Map<String, ItemInfo> FAKE_ITEMS = Map.ofEntries(
            // 엔진/오일
            Map.entry("ENG-OIL-5W30-1L",   new ItemInfo("ENG-OIL-5W30-1L",   "엔진오일 5W-30 1L",       9500,  "EA",  true)),
            Map.entry("ENG-OIL-5W30-4L",   new ItemInfo("ENG-OIL-5W30-4L",   "엔진오일 5W-30 4L",      28000,  "EA",  true)),
            Map.entry("ENG-OIL-0W20-4L",   new ItemInfo("ENG-OIL-0W20-4L",   "엔진오일 0W-20 4L",      35000,  "EA",  true)),
            Map.entry("ENG-OIL-15W40-4L",  new ItemInfo("ENG-OIL-15W40-4L",  "엔진오일 15W-40 4L",     26000,  "EA",  false)),
            Map.entry("MIS-OIL-ATF-4L",    new ItemInfo("MIS-OIL-ATF-4L",    "미션오일 ATF 4L",        32000,  "EA",  true)),
            Map.entry("GEAR-OIL-75W90-1L", new ItemInfo("GEAR-OIL-75W90-1L", "기어오일 75W-90 1L",      9500,  "EA",  true)),
            // 엔진/필터
            Map.entry("OIL-FLT-001",       new ItemInfo("OIL-FLT-001",       "오일필터",                3200,  "EA",  true)),
            Map.entry("AIR-FLT-002",       new ItemInfo("AIR-FLT-002",       "에어필터",                4500,  "EA",  true)),
            Map.entry("CAB-FLT-003",       new ItemInfo("CAB-FLT-003",       "캐빈필터",                8000,  "EA",  true)),
            Map.entry("FUEL-FLT-004",      new ItemInfo("FUEL-FLT-004",      "연료필터",               12500,  "EA",  true)),
            // 점화
            Map.entry("SPK-PLG-IRD-04",    new ItemInfo("SPK-PLG-IRD-04",    "스파크플러그 이리듐 4P",  28000,  "SET", true)),
            Map.entry("SPK-PLG-PLT-04",    new ItemInfo("SPK-PLG-PLT-04",    "스파크플러그 백금 4P",    22000,  "SET", true)),
            Map.entry("IGN-COIL-V6-01",    new ItemInfo("IGN-COIL-V6-01",    "점화코일 V6 엔진용",      45000,  "EA",  true)),
            Map.entry("PLG-CBL-SET-01",    new ItemInfo("PLG-CBL-SET-01",    "플러그케이블 세트",       18000,  "SET", true)),
            // 제동
            Map.entry("BRK-PAD-FR-001",    new ItemInfo("BRK-PAD-FR-001",    "브레이크 패드 (전륜)",    38500,  "SET", true)),
            Map.entry("BRK-PAD-RR-001",    new ItemInfo("BRK-PAD-RR-001",    "브레이크 패드 (후륜)",    35000,  "SET", true)),
            Map.entry("BRK-DSC-FR-001",    new ItemInfo("BRK-DSC-FR-001",    "브레이크 디스크 (전륜)",  68000,  "EA",  true)),
            Map.entry("BRK-DSC-RR-001",    new ItemInfo("BRK-DSC-RR-001",    "브레이크 디스크 (후륜)",  58000,  "EA",  true)),
            Map.entry("BRK-CAL-FR-001",    new ItemInfo("BRK-CAL-FR-001",    "브레이크 캘리퍼 (전륜)", 145000,  "EA",  true)),
            Map.entry("BRK-FLU-DOT4-1L",   new ItemInfo("BRK-FLU-DOT4-1L",  "브레이크 액 DOT4 1L",     6500,  "EA",  true)),
            // 동력전달
            Map.entry("CLT-DSK-MED-01",    new ItemInfo("CLT-DSK-MED-01",    "클러치 디스크 (중형)",   145000,  "EA",  true)),
            Map.entry("CLT-CVR-MED-01",    new ItemInfo("CLT-CVR-MED-01",    "클러치 커버 (중형)",      98000,  "EA",  true)),
            Map.entry("TIM-BLT-V6-02",     new ItemInfo("TIM-BLT-V6-02",     "타이밍벨트 V6 엔진용",   32000,  "EA",  true)),
            Map.entry("CV-JNT-FR-01",      new ItemInfo("CV-JNT-FR-01",      "CV조인트 (전륜)",         88000,  "EA",  true)),
            Map.entry("DRV-SHF-RR-01",     new ItemInfo("DRV-SHF-RR-01",     "드라이브샤프트 (후륜)",  165000,  "EA",  true)),
            // 현가·조향
            Map.entry("SHK-ABS-FR-11",     new ItemInfo("SHK-ABS-FR-11",     "쇼크업소버 (전륜)",       82000,  "EA",  true)),
            Map.entry("SHK-ABS-RR-11",     new ItemInfo("SHK-ABS-RR-11",     "쇼크업소버 (후륜)",       78000,  "EA",  true)),
            Map.entry("SPR-COL-FR-01",     new ItemInfo("SPR-COL-FR-01",     "스프링 (전륜)",           45000,  "EA",  true)),
            Map.entry("TIE-ROD-LH-01",     new ItemInfo("TIE-ROD-LH-01",     "타이로드 (좌)",           22000,  "EA",  true)),
            Map.entry("STB-LNK-FR-01",     new ItemInfo("STB-LNK-FR-01",     "스태빌라이저 링크 (전륜)",18500,  "EA",  true)),
            // 전장
            Map.entry("BAT-12V-60",        new ItemInfo("BAT-12V-60",        "배터리 12V 60Ah",         95000,  "EA",  true)),
            Map.entry("BAT-12V-80",        new ItemInfo("BAT-12V-80",        "배터리 12V 80Ah",        115000,  "EA",  true)),
            Map.entry("HLT-LED-LH-01",     new ItemInfo("HLT-LED-LH-01",     "헤드라이트 LED (좌)",    185000,  "EA",  true)),
            Map.entry("TLT-LED-LH-01",     new ItemInfo("TLT-LED-LH-01",     "테일램프 LED (좌)",       72000,  "EA",  true)),
            Map.entry("RLY-12V-30A-01",    new ItemInfo("RLY-12V-30A-01",    "릴레이 12V 30A",           8500,  "EA",  true)),
            Map.entry("O2-SNS-UP-01",      new ItemInfo("O2-SNS-UP-01",      "산소센서 (상류)",          68000,  "EA",  true)),
            // 외장·기타
            Map.entry("WPR-BLD-24",        new ItemInfo("WPR-BLD-24",        "와이퍼 블레이드 24인치",  12000,  "EA",  true)),
            Map.entry("WPR-BLD-20",        new ItemInfo("WPR-BLD-20",        "와이퍼 블레이드 20인치",  10000,  "EA",  true)),
            Map.entry("WPR-BLD-22",        new ItemInfo("WPR-BLD-22",        "와이퍼 블레이드 22인치",  11000,  "EA",  false)),
            Map.entry("TIR-205-55-16",     new ItemInfo("TIR-205-55-16",     "타이어 205/55 R16",       95000,  "EA",  true)),
            Map.entry("TIR-225-45-17",     new ItemInfo("TIR-225-45-17",     "타이어 225/45 R17",      135000,  "EA",  true)),
            Map.entry("WSH-FLU-2L",        new ItemInfo("WSH-FLU-2L",        "워셔액 2L",                4500,  "EA",  true))
    );

    @Override
    public Optional<ItemInfo> findBySku(String sku) {
        return Optional.ofNullable(FAKE_ITEMS.get(sku));
    }

    @Override
    public Map<String, ItemInfo> findBySkus(Collection<String> skus) {
        if (skus == null || skus.isEmpty()) return Map.of();
        return skus.stream()
                .distinct()
                .filter(FAKE_ITEMS::containsKey)
                .collect(Collectors.toMap(Function.identity(), FAKE_ITEMS::get));
    }
}
