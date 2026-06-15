package com.pkm.salesbackend.infrastructure.item.service;

import com.pkm.salesbackend.domain.so.service.SalesItemClient;
import com.pkm.salesbackend.global.exception.ExternalServiceException;
import com.pkm.salesbackend.infrastructure.item.client.ItemApiClient;
import com.pkm.salesbackend.infrastructure.item.dto.ItemApiResponse;
import com.pkm.salesbackend.infrastructure.item.dto.ItemBatchRequest;
import com.pkm.salesbackend.infrastructure.item.dto.ItemBatchResponse;
import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Item 서비스 실 HTTP 구현체. {@code @Profile("!mock-item")} — mock-item 프로파일을 빼면 이 빈이 활성화되어
 * {@link com.pkm.salesbackend.infrastructure.item.service.MockSalesItemClient Mock}을 대체한다.
 *
 * <p>예외 매핑(기존 Mock 시맨틱 유지 — 서비스 레이어 로직 무변경):
 * <ul>
 *   <li>단건 404 → {@code Optional.empty()} (서비스가 {@code ItemNotFoundException}으로 판단)</li>
 *   <li>다건 → 존재하는 것만 맵에 담는다(없는 sku는 예외 없이 누락 — 서비스가 containsKey로 처리)</li>
 *   <li>5xx·타임아웃·연결 실패 → {@link ExternalServiceException}(핸들러가 503)</li>
 * </ul>
 */
@Component
@Profile("!mock-item")
@RequiredArgsConstructor
public class SalesItemClientImpl implements SalesItemClient {

    private final ItemApiClient itemApiClient;

    @Override
    public Optional<ItemInfo> findBySku(String sku) {
        try {
            ItemApiResponse r = itemApiClient.getItem(sku);
            return r == null ? Optional.empty() : Optional.of(toInfo(r));   // null 바디 → "없음" 취급(NPE 방지)
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();                       // 404 → 도메인 의미 "없음"
        } catch (RestClientException e) {
            throw new ExternalServiceException("Item 서비스 호출 실패: sku=" + sku, e);
        }
    }

    @Override
    public Map<String, ItemInfo> findBySkus(Collection<String> skus) {
        if (skus == null || skus.isEmpty()) {
            return Map.of();   // 빈 요청은 Item에 보내지 않는다(Item은 빈 skus를 400으로 거부).
        }
        try {
            ItemBatchResponse resp = itemApiClient.getItemsBatch(
                    new ItemBatchRequest(skus.stream().distinct().toList()));
            // 응답 바디 또는 items가 null이어도 NPE 없이 빈 결과로 처리.
            List<ItemBatchResponse.Item> items =
                    (resp != null && resp.items() != null) ? resp.items() : List.of();
            // 존재하는 것만 매핑 — 없는 sku는 누락(Mock과 동일 시맨틱). sku 중복 시 먼저 것 유지.
            return items.stream().collect(Collectors.toMap(
                    ItemBatchResponse.Item::sku, SalesItemClientImpl::toInfo, (a, b) -> a));
        } catch (RestClientException e) {
            throw new ExternalServiceException("Item 서비스 배치 조회 실패: skus=" + skus, e);
        }
    }

    private static ItemInfo toInfo(ItemApiResponse r) {
        return new ItemInfo(r.sku(), r.name(), r.unitPrice(), r.unit(), r.active());
    }

    private static ItemInfo toInfo(ItemBatchResponse.Item i) {
        return new ItemInfo(i.sku(), i.name(), i.unitPrice(), i.unit(), i.active());
    }
}
