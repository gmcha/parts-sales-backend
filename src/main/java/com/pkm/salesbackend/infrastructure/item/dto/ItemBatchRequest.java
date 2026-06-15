package com.pkm.salesbackend.infrastructure.item.dto;

import java.util.List;

/**
 * Item 배치 조회({@code POST /api/items/batch}, Item-008) 요청 바디.
 * skus는 1개 이상이어야 한다(빈 배열은 Item이 400). 중복은 Item이 무시한다.
 */
public record ItemBatchRequest(List<String> skus) {}
