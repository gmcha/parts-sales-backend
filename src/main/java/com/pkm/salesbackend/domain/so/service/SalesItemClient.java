package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;

import java.util.Collection;
import java.util.Map;

public interface SalesItemClient {
    // Sales는 발주 라인 SKU들을 항상 일괄 검증·스냅샷한다 → 다건 조회만 필요(ISP). 단건은 두지 않는다.
    Map<String, ItemInfo> findBySkus(Collection<String> skus);
}
