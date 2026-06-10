package com.pkm.salesbackend.domain.so.exception;

/** 사용자 요청 파라미터가 유효하지 않을 때(기간 초과·페이지 크기 등) → 400. */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
