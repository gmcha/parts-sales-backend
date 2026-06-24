package com.pkm.salesbackend.infrastructure.activity.service;

import com.pkm.salesbackend.domain.so.service.SalesActivityAction;
import com.pkm.salesbackend.infrastructure.activity.client.ActivityApiClient;
import com.pkm.salesbackend.infrastructure.activity.dto.ActivityRecordRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * 작업 이력 실 구현체의 두 계약 검증: ① SO 작업은 action·targetCode만 보낸다(수량·부품 null),
 * ② 다운스트림 실패를 삼켜 본 작업을 깨지 않는다(best-effort).
 */
class SalesActivityClientImplTest {

    @Test
    void sends_action_and_targetCode_only() {
        List<ActivityRecordRequest> captured = new ArrayList<>();
        ActivityApiClient fake = captured::add;   // 단일 메서드 인터페이스 → 람다
        SalesActivityClientImpl client = new SalesActivityClientImpl(fake);

        client.record(SalesActivityAction.SO_APPROVE, "SO-2026-0123");

        assertThat(captured).hasSize(1);
        ActivityRecordRequest sent = captured.get(0);
        assertThat(sent.action()).isEqualTo("SO_APPROVE");
        assertThat(sent.targetCode()).isEqualTo("SO-2026-0123");
        assertThat(sent.quantity()).isNull();
        assertThat(sent.itemId()).isNull();
        assertThat(sent.itemSku()).isNull();
        assertThat(sent.itemName()).isNull();
    }

    @Test
    void item_movement_sends_quantity_and_item_fields() {
        List<ActivityRecordRequest> captured = new ArrayList<>();
        ActivityApiClient fake = captured::add;
        SalesActivityClientImpl client = new SalesActivityClientImpl(fake);

        // 입고(GR_RECEIVE)는 라인 단위 1건 — 수량·부품 스냅샷을 함께 보낸다(itemId는 미보관이라 null).
        client.recordItemMovement(SalesActivityAction.GR_RECEIVE, "SO-2026-0123",
                21, null, "ENG-OIL-5W30-1L", "엔진오일 5W-30 1L");

        assertThat(captured).hasSize(1);
        ActivityRecordRequest sent = captured.get(0);
        assertThat(sent.action()).isEqualTo("GR_RECEIVE");
        assertThat(sent.targetCode()).isEqualTo("SO-2026-0123");
        assertThat(sent.quantity()).isEqualTo(21);
        assertThat(sent.itemSku()).isEqualTo("ENG-OIL-5W30-1L");
        assertThat(sent.itemName()).isEqualTo("엔진오일 5W-30 1L");
        assertThat(sent.itemId()).isNull();
    }

    @Test
    void item_movement_carries_hq_issue_action() {
        List<ActivityRecordRequest> captured = new ArrayList<>();
        ActivityApiClient fake = captured::add;
        SalesActivityClientImpl client = new SalesActivityClientImpl(fake);

        // 본사 승인 시 출고(HQ_ISSUE)도 같은 경로로 라인 단위 1건씩 수량·부품을 보낸다.
        client.recordItemMovement(SalesActivityAction.HQ_ISSUE, "SO-2026-0123",
                7, null, "ENG-OIL-5W30-1L", "엔진오일 5W-30 1L");

        assertThat(captured).hasSize(1);
        ActivityRecordRequest sent = captured.get(0);
        assertThat(sent.action()).isEqualTo("HQ_ISSUE");
        assertThat(sent.quantity()).isEqualTo(7);
        assertThat(sent.itemSku()).isEqualTo("ENG-OIL-5W30-1L");
    }

    @Test
    void item_movement_swallows_downstream_failure_best_effort() {
        ActivityApiClient failing = req -> { throw new RestClientException("boom"); };
        SalesActivityClientImpl client = new SalesActivityClientImpl(failing);

        // 입출고 기록 실패도 본 작업(입고/출고 처리)을 깨면 안 된다.
        assertThatCode(() -> client.recordItemMovement(
                SalesActivityAction.HQ_ISSUE, "SO-2026-0001", 5, null, "SKU-1", "부품1"))
                .doesNotThrowAnyException();
    }

    @Test
    void swallows_downstream_failure_best_effort() {
        ActivityApiClient failing = req -> { throw new RestClientException("boom"); };
        SalesActivityClientImpl client = new SalesActivityClientImpl(failing);

        // 기록 실패가 호출부로 전파되면 안 된다 — 본 작업(발주 생성/승인 등)이 503으로 뒤집힘.
        assertThatCode(() -> client.record(SalesActivityAction.SO_CREATE, "SO-2026-0001"))
                .doesNotThrowAnyException();
    }

    @Test
    void swallows_downstream_4xx_response_with_body_best_effort() {
        // 응답 바디가 있는 4xx(RestClientResponseException)는 별도 분기에서 status+스니펫을 남기고 삼킨다.
        // 이 분기도 호출부로 예외를 전파하지 않아야 한다.
        byte[] body = "{\"code\":\"COMMON_INVALID_INPUT\",\"detail\":\"action: must not be null\"}"
                .getBytes(StandardCharsets.UTF_8);
        ActivityApiClient failing = req -> {
            throw new RestClientResponseException(
                    "400 Bad Request", 400, "Bad Request", null, body, StandardCharsets.UTF_8);
        };
        SalesActivityClientImpl client = new SalesActivityClientImpl(failing);

        assertThatCode(() -> client.record(SalesActivityAction.SO_SUBMIT, "SO-2026-0123"))
                .doesNotThrowAnyException();
    }
}
