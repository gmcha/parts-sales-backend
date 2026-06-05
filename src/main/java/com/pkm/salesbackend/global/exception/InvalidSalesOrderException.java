package com.pkm.salesbackend.global.exception;

public class InvalidSalesOrderException extends RuntimeException {
    public InvalidSalesOrderException(String message) {
        super(message);
    }
}
