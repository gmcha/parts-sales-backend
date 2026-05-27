package com.pkm.salesbackend.global.common;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;

public record ApiResponse<T>(
        int status,
        String message,
        T data,                          // null이어도 그냥 포함
        @JsonFormat(
                shape = JsonFormat.Shape.STRING,
                pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'",
                timezone = "UTC"
        )
        LocalDateTime timestamp
) {
    // 200 ok 단, 데이터 null (로그인 화원가입 등 받을 데이터가 필요없고 메시지만 필요할 때)
    public static <T> ApiResponse<T> success(String message) {
        return new ApiResponse<>(HttpStatus.OK.value(), message, null, LocalDateTime.now());
    }

    // 200 ok (데이터가 존재 할 때)
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(HttpStatus.OK.value(), message, data, LocalDateTime.now());
    }
    // 201 (생성 성공)
    public static <T> ApiResponse<T> created(String message, T data) {
        return new ApiResponse<>(HttpStatus.CREATED.value(), message, data, LocalDateTime.now());
    }
    // 에러 메시지 (GlobalExceptionHandler 등이 사용)
    public static <T> ApiResponse<T> error(HttpStatus status, String message) {
        return new ApiResponse<>(status.value(), message, null, LocalDateTime.now());
    }
}