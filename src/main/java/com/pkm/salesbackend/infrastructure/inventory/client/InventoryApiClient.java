package com.pkm.salesbackend.infrastructure.inventory.client;

import com.pkm.salesbackend.infrastructure.inventory.dto.StockBatchGetRequest;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockBatchGetResponse;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockBranchInboundRequest;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockOutboundRequest;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Inventory 서비스 HTTP 호출 규약(@HttpExchange 선언형). 인프라 소유 — 도메인은 이 존재를 모른다.
 *
 * <p>상태 변경(출고·지점입고)은 멱등 규약(§2.1)에 따라 멱등키를 {@code Idempotency-Key} 헤더로만 보낸다
 * (바디엔 도메인 데이터만). 성공 시 204(본문 없음)라 반환 타입은 {@code void}.
 * 조회(창고·재고배치)는 멱등키가 없다(영속 아님).
 */
@HttpExchange("/api")
public interface InventoryApiClient {

    /** 출고 처리(본사 재고 −) — SO 승인. 멱등키 = soNumber. 성공 204. */
    @PostExchange("/stocks/outbound")
    void outbound(@RequestHeader("Idempotency-Key") String idempotencyKey,
                  @RequestBody StockOutboundRequest request);

    /** 지점 입고 처리(지점 재고 +) — SO 도착 확인. 멱등키 = soNumber. 성공 204. */
    @PostExchange("/stocks/branch-inbound")
    void branchInbound(@RequestHeader("Idempotency-Key") String idempotencyKey,
                       @RequestBody StockBranchInboundRequest request);

    /** 특정 창고 다건 재고 조회(가용 확인). 재고 행 있는 sku만 응답(없는 것 생략). */
    @PostExchange("/stocks/batch-get")
    StockBatchGetResponse batchGetStocks(@RequestBody StockBatchGetRequest request);

    /** 창고 단건 조회. 없으면 404. */
    @GetExchange("/warehouses/{code}")
    WarehouseApiResponse getWarehouse(@PathVariable("code") String code);
}
