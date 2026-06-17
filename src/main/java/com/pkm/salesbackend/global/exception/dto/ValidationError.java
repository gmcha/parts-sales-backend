package com.pkm.salesbackend.global.exception.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 검증 실패 응답 {@code errors[]} 배열의 한 항목(에러표준 §3.1).
 * 필드 제약은 {@code field}를 포함하고, 클래스레벨/글로벌 제약(ObjectError)은 특정 필드가 없어
 * {@code field}가 null → {@code @JsonInclude(NON_NULL)}로 키를 생략한다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ValidationError(String field, String message) {}
