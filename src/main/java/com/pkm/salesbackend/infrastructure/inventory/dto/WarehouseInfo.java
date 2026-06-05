package com.pkm.salesbackend.infrastructure.inventory.dto;

public record WarehouseInfo(
        String code,
        String name,
        String type,
        boolean active
) {}
