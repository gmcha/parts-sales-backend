package com.pkm.salesbackend.infrastructure.item.dto;

public record ItemInfo(
        String sku,
        String name,
        Integer unitPrice,
        String unit,
        boolean active
) {}
