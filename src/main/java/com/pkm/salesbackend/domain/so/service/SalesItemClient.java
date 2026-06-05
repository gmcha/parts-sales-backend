package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface SalesItemClient {
    Optional<ItemInfo> findBySku(String sku);
    Map<String, ItemInfo> findBySkus(Collection<String> skus);
}
