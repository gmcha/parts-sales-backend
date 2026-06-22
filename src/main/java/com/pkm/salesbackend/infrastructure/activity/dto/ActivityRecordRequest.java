package com.pkm.salesbackend.infrastructure.activity.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * userbackend 작업 이력 기록 API({@code POST /api/activities}) 요청 바디 — 외부 스키마 그대로(인프라 소유).
 *
 * <p>{@code category}는 userbackend가 {@code action}에서 파생하므로 보내지 않고, 작업자/소속은 전파된 JWT로
 * userbackend가 확정한다. {@code quantity}는 입고/출고일 때만 유효한데 Sales는 SO 계열만 기록하므로 항상 null.
 * {@code @JsonInclude(NON_NULL)} — null 필드는 직렬화에서 제외해 SO 작업은 {@code {action, targetCode}}만 보낸다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityRecordRequest(
        String action,
        Integer quantity,
        Long itemId,
        String itemSku,
        String itemName,
        String targetCode
) {}
