package com.pkm.salesbackend.domain.so.exception;

public class InvalidSalesOrderException extends RuntimeException {
    public InvalidSalesOrderException(String message) {
        super(message);
    }
}
