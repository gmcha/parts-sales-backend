package com.pkm.salesbackend.infrastructure.activity.service;

import com.pkm.salesbackend.domain.so.service.SalesActivityAction;
import com.pkm.salesbackend.domain.so.service.SalesActivityClient;
import com.pkm.salesbackend.infrastructure.activity.client.ActivityApiClient;
import com.pkm.salesbackend.infrastructure.activity.dto.ActivityRecordRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

/**
 * 작업 이력 기록 실 HTTP 구현체. {@code @Profile("!mock-activity")} — mock-activity 프로파일을 빼면 활성화되어
 * {@link MockSalesActivityClient Mock}을 대체한다(통신 컨벤션 v1.2, User/Item과 동일 패턴).
 *
 * <p><b>best-effort</b>: 작업 이력은 부가 기능이라 기록 실패가 본 작업(발주 생성/수정/승인 등)을 깨면 안 된다.
 * 다른 클라이언트의 "실패 → 503"과 달리, 다운스트림 실패를 삼키고(WARN 로그) 정상 반환한다 — 호출부는
 * 본 작업 커밋 직후 트랜잭션 밖에서 이걸 호출하므로, 던지면 이미 성공한 작업이 503으로 뒤집힌다.
 */
@Slf4j
@Component
@Profile("!mock-activity")
@RequiredArgsConstructor
public class SalesActivityClientImpl implements SalesActivityClient {

    // 운영 로그에 남길 응답 바디 스니펫 최대 길이 — 전체 원문 노출(내부 오류 상세·식별자)을 피한다.
    private static final int MAX_BODY_SNIPPET = 200;

    private final ActivityApiClient activityApiClient;

    @Override
    public void record(SalesActivityAction action, String targetCode) {
        // SO 계열은 수량·부품 정보가 없어 action과 대상 문서만 보낸다(나머지 필드는 null → NON_NULL로 미직렬화).
        send(action, targetCode, new ActivityRecordRequest(
                action.name(), null, null, null, null, targetCode));
    }

    @Override
    public void recordItemMovement(SalesActivityAction action, String targetCode,
                                   int quantity, Long itemId, String itemSku, String itemName) {
        // 입출고 계열은 수량·부품 정보를 함께 보낸다(설계서: quantity는 입고/출고일 때만 유효·필수). SO 라인 단위 1건.
        send(action, targetCode, new ActivityRecordRequest(
                action.name(), quantity, itemId, itemSku, itemName, targetCode));
    }

    /** 작업 이력 1건 전송 — best-effort로 다운스트림 실패를 삼킨다(WARN 로그). SO/입고 공통 경로. */
    private void send(SalesActivityAction action, String targetCode, ActivityRecordRequest request) {
        try {
            activityApiClient.record(request);
        } catch (RestClientResponseException e) {
            // 다운스트림 4xx/5xx 거절 — 상태코드 중심으로 남기고 응답 바디는 앞부분 스니펫만 남긴다.
            // 원문 전체엔 내부 오류 상세·식별자가 섞일 수 있어 운영 로그 노출을 피한다. best-effort라 본 작업엔 영향 없음.
            log.warn("작업 이력 기록 실패(무시): action={}, targetCode={}, status={}, bodySnippet={}",
                    action, targetCode, e.getStatusCode(), bodySnippet(e.getResponseBodyAsString()));
        } catch (RuntimeException e) {
            // 타임아웃·연결 실패 등 응답 바디 없는 실패 — 마찬가지로 삼킨다.
            log.warn("작업 이력 기록 실패(무시): action={}, targetCode={}", action, targetCode, e);
        }
    }

    /** 응답 바디를 운영 로그에 안전하게 남기도록 공백 정리 후 앞부분만 잘라낸다(장문·민감정보 노출 방지). */
    private static String bodySnippet(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String trimmed = body.strip();
        return trimmed.length() <= MAX_BODY_SNIPPET
                ? trimmed
                : trimmed.substring(0, MAX_BODY_SNIPPET) + "…(truncated)";
    }
}
