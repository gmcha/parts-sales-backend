package com.pkm.salesbackend.infrastructure.activity.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SO 작업 이력 바디는 {@code action}·{@code targetCode}만 직렬화되고 나머지(quantity·item*)는 빠져야 한다
 * (@JsonInclude(NON_NULL)). category는 애초에 필드가 없어 보내지 않는다(서버가 action에서 파생).
 */
class ActivityRecordRequestSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serializes_only_action_and_targetCode_for_so_actions() throws Exception {
        ActivityRecordRequest request = new ActivityRecordRequest(
                "SO_SUBMIT", null, null, null, null, "SO-2026-0123");

        String json = objectMapper.writeValueAsString(request);

        assertThat(json).contains("\"action\":\"SO_SUBMIT\"");
        assertThat(json).contains("\"targetCode\":\"SO-2026-0123\"");
        assertThat(json).doesNotContain("quantity");
        assertThat(json).doesNotContain("itemId");
        assertThat(json).doesNotContain("itemSku");
        assertThat(json).doesNotContain("itemName");
        assertThat(json).doesNotContain("category");
    }

    @Test
    void serializes_quantity_and_item_fields_for_inbound() throws Exception {
        // 입고(GR_RECEIVE)는 수량·부품을 동반한다. itemId는 Sales가 보관하지 않아 null → NON_NULL로 빠진다.
        ActivityRecordRequest request = new ActivityRecordRequest(
                "GR_RECEIVE", 21, null, "ENG-OIL-5W30-1L", "엔진오일 5W-30 1L", "SO-2026-0123");

        String json = objectMapper.writeValueAsString(request);

        assertThat(json).contains("\"action\":\"GR_RECEIVE\"");
        assertThat(json).contains("\"quantity\":21");
        assertThat(json).contains("\"itemSku\":\"ENG-OIL-5W30-1L\"");
        assertThat(json).contains("\"itemName\":\"엔진오일 5W-30 1L\"");
        assertThat(json).contains("\"targetCode\":\"SO-2026-0123\"");
        assertThat(json).doesNotContain("itemId");   // null → 미직렬화
        assertThat(json).doesNotContain("category"); // 서버가 action에서 파생
    }
}
