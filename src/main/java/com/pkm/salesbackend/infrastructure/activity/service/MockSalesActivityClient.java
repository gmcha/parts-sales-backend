package com.pkm.salesbackend.infrastructure.activity.service;

import com.pkm.salesbackend.domain.so.service.SalesActivityAction;
import com.pkm.salesbackend.domain.so.service.SalesActivityClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 작업 이력 기록 Mock. {@code @Profile("mock-activity")} — userbackend 없이 로컬/테스트로 돌릴 때 활성화.
 * 실제 호출 없이 기록 의도만 로그로 남긴다.
 */
@Slf4j
@Component
@Profile("mock-activity")
public class MockSalesActivityClient implements SalesActivityClient {

    @Override
    public void record(SalesActivityAction action, String targetCode) {
        log.info("[mock-activity] 작업 이력 기록 생략: action={}, targetCode={}", action, targetCode);
    }

    @Override
    public void recordItemMovement(SalesActivityAction action, String targetCode,
                                   int quantity, Long itemId, String itemSku, String itemName) {
        log.info("[mock-activity] 작업 이력 기록 생략: action={}, targetCode={}, quantity={}, itemSku={}",
                action, targetCode, quantity, itemSku);
    }
}
