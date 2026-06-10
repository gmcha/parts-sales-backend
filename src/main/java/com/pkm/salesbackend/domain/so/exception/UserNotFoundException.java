package com.pkm.salesbackend.domain.so.exception;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException(String sub) {
        super("사용자를 찾을 수 없습니다: sub=" + sub);
    }
}
