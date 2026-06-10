package com.pkm.salesbackend.domain.so.exception;

public class WarehouseNotFoundException extends RuntimeException {
    public WarehouseNotFoundException(String code) {
        super("존재하지 않는 창고입니다: code=" + code);
    }
}
