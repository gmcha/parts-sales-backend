package com.pkm.salesbackend.domain.so.exception;

public class ItemNotFoundException extends RuntimeException {
    public ItemNotFoundException(String sku) {
        super("부품을 찾을 수 없습니다: sku=" + sku);
    }
}
