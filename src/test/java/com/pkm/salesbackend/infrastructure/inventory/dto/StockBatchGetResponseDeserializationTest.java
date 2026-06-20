package com.pkm.salesbackend.infrastructure.inventory.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Inventory가 status="NONE"(품절)을 실어 보낸 batch-get 응답이 InvalidFormatException 없이 역직렬화되는지 검증.
 * {@link StockStatus}에 NONE이 없던 시절엔 이 역직렬화가 실패 → SalesInventoryClientImpl이 503으로 끊겼다(배포 블로커).
 */
class StockBatchGetResponseDeserializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void deserializes_status_NONE_in_batch_get_response() throws Exception {
        String json = """
                {
                  "content": [
                    {"sku":"ENG-OIL-5W30-1L","currentStock":10,"availableStock":0,"safetyStock":5,"status":"NONE"},
                    {"sku":"OIL-FLT-001","currentStock":3,"availableStock":2,"safetyStock":5,"status":"SHORTAGE"},
                    {"sku":"AIR-FLT-002","currentStock":50,"availableStock":48,"safetyStock":5,"status":"NORMAL"}
                  ]
                }
                """;

        StockBatchGetResponse resp = objectMapper.readValue(json, StockBatchGetResponse.class);

        assertThat(resp.content()).hasSize(3);
        assertThat(resp.content().get(0).status()).isEqualTo(StockStatus.NONE);
        assertThat(resp.content().get(1).status()).isEqualTo(StockStatus.SHORTAGE);
        assertThat(resp.content().get(2).status()).isEqualTo(StockStatus.NORMAL);
    }
}
