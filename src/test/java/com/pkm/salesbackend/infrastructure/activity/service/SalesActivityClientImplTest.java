package com.pkm.salesbackend.infrastructure.activity.service;

import com.pkm.salesbackend.domain.so.service.SalesActivityAction;
import com.pkm.salesbackend.infrastructure.activity.client.ActivityApiClient;
import com.pkm.salesbackend.infrastructure.activity.dto.ActivityRecordRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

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
    void swallows_downstream_failure_best_effort() {
        ActivityApiClient failing = req -> { throw new RestClientException("boom"); };
        SalesActivityClientImpl client = new SalesActivityClientImpl(failing);

        // 기록 실패가 호출부로 전파되면 안 된다 — 본 작업(발주 생성/승인 등)이 503으로 뒤집힘.
        assertThatCode(() -> client.record(SalesActivityAction.SO_CREATE, "SO-2026-0001"))
                .doesNotThrowAnyException();
    }
}
