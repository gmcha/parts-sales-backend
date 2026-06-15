package com.pkm.salesbackend.infrastructure.item.client;

import com.pkm.salesbackend.infrastructure.item.dto.ItemBatchRequest;
import com.pkm.salesbackend.infrastructure.item.dto.ItemBatchResponse;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Item 서비스 HTTP 호출 규약(@HttpExchange 선언형). 인프라 소유 — 도메인은 이 존재를 모른다.
 *
 * <p>다건: {@code POST /api/items/batch} (Item-008) — {@code {skus:[...]}} → {@code {items:[...]}}.
 * 존재하는 SKU만, 비활성 포함, 순서 미보장. 빈 skus는 400.
 * (Sales는 발주 라인 SKU를 항상 일괄 처리하므로 단건 조회는 두지 않는다.)
 */
@HttpExchange("/api/items")
public interface ItemApiClient {

    @PostExchange("/batch")
    ItemBatchResponse getItemsBatch(@RequestBody ItemBatchRequest request);
}
