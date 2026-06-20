package com.pkm.salesbackend.infrastructure.inventory.service;

import com.pkm.salesbackend.domain.so.exception.InsufficientStockException;
import com.pkm.salesbackend.domain.so.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.domain.so.exception.OutboundItemNotFoundException;
import com.pkm.salesbackend.domain.so.exception.WarehouseNotFoundException;
import com.pkm.salesbackend.domain.so.service.SalesInventoryClient;
import com.pkm.salesbackend.global.exception.ExternalServiceException;
import com.pkm.salesbackend.infrastructure.inventory.client.InventoryApiClient;
import com.pkm.salesbackend.infrastructure.inventory.dto.InboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.OutboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockBatchGetRequest;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockBatchGetResponse;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockBranchInboundRequest;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockOutboundRequest;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseApiResponse;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Inventory 서비스 실 HTTP 구현체. {@code @Profile("!mock-inventory")} — mock-inventory 프로파일을 빼면 이 빈이
 * 활성화되어 {@link MockSalesInventoryClient Mock}을 대체한다(통신 컨벤션 v1.2, Item·User와 동일 패턴).
 *
 * <p><b>멱등(상태 변경 — 출고·지점입고)</b>: 멱등키(soNumber)를 {@code Idempotency-Key} 헤더로만 보내고
 * (바디엔 도메인 데이터만 — 규약 §2.1), 응답을 멱등 규약 §3대로 분기한다:
 * <ul>
 *   <li>204 / 멱등 백스톱(409 {@code STOCK_MOVEMENT_ALREADY_PROCESSED}) → "이미 반영됨 = 성공"으로 정상 종료</li>
 *   <li>처리 중(409 {@code COMMON_CONCURRENT_REQUEST})·5xx·타임아웃 → 503(+Retry-After)으로 끊어 같은 키 재시도 유도</li>
 *   <li>도메인 4xx(가용 부족·미취급·창고 유형/부재) → 의미 있는 도메인 예외로 변환</li>
 *   <li>그 외 4xx(키 누락/불일치·검증 실패 등 Sales 측 계약 위반) → 재시도 금지 → 500으로 드러냄</li>
 * </ul>
 *
 * <p><b>조회(창고·재고배치)</b>: Mock 시맨틱 유지 — 404는 도메인 의미로, 그 외 실패는
 * {@link ExternalServiceException}(503)으로 변환. 재고배치 응답에 생략된 sku는 0(empty)으로 정규화한다.
 */
@Slf4j
@Component
@Profile("!mock-inventory")
@RequiredArgsConstructor
public class SalesInventoryClientImpl implements SalesInventoryClient {

    // 멱등 백스톱: 같은 키가 TTL 후 다시 와도 이미 반영됨 → 성공 간주(규약 §3 참고 문단).
    private static final String CODE_ALREADY_PROCESSED = "STOCK_MOVEMENT_ALREADY_PROCESSED";
    // 처리 중(동시) → 백오프 재시도 대상(규약 §2.5).
    private static final String CODE_CONCURRENT = "COMMON_CONCURRENT_REQUEST";
    private static final String CODE_STOCK_NOT_FOUND = "STOCK_NOT_FOUND";
    private static final String CODE_WAREHOUSE_NOT_FOUND = "WAREHOUSE_NOT_FOUND";
    private static final String CODE_INSUFFICIENT = "STOCK_AVAILABLE_INSUFFICIENT";
    private static final String CODE_TYPE_MISMATCH = "STOCK_WAREHOUSE_TYPE_MISMATCH";

    private final InventoryApiClient inventoryApiClient;

    @Override
    public Optional<WarehouseInfo> findWarehouseByCode(String code) {
        try {
            WarehouseApiResponse r = inventoryApiClient.getWarehouse(code);
            if (r == null) {
                // 2xx인데 빈 바디 = 계약 위반 → "없음"(404)이 아니라 다운스트림 비정상으로 503 처리(에러표준 §4).
                throw new ExternalServiceException("Inventory 창고 조회가 빈 바디를 반환(계약 위반): code=" + code);
            }
            // Sales가 쓰는 필드만 도메인 DTO로 매핑(외부 스키마 격리: id·address·createdAt은 버림).
            return Optional.of(new WarehouseInfo(r.code(), r.name(), r.type(), r.active()));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();   // 404 → 도메인 의미 "없음"(호출부가 WarehouseNotFound로 처리)
        } catch (RestClientException e) {
            throw new ExternalServiceException("Inventory 창고 조회 실패: code=" + code, e);
        }
    }

    @Override
    public void requestOutbound(OutboundCommand command) {
        List<StockOutboundRequest.Item> items = command.items().stream()
                .map(i -> new StockOutboundRequest.Item(i.sku(), i.quantity()))
                .toList();
        try {
            // 멱등키(soNumber)는 헤더로만, 바디(StockOutboundRequest)엔 창고·항목만(규약 §2.1).
            inventoryApiClient.outbound(command.soNumber(),
                    new StockOutboundRequest(command.warehouseCode(), items));
            // 204 → 출고 반영 완료.
        } catch (RestClientResponseException e) {
            // 4xx/5xx(본문 있음) → 멱등 규약 §3 분기. 던지지 않고 반환 = 멱등 replay(이미 반영됨) → 성공 종료.
            handleMovementError(e, command.warehouseCode(), command.soNumber(), "출고");
        } catch (RestClientException e) {
            // 타임아웃·연결 실패: Inventory가 처리했는지 불명 → 503. 같은 soNumber 재시도해도 이중 반영 없음(규약 §5).
            throw new ExternalServiceException("Inventory 출고 호출 실패: soNumber=" + command.soNumber(), e);
        }
    }

    @Override
    public void requestInbound(InboundCommand command) {
        List<StockBranchInboundRequest.Item> items = command.items().stream()
                .map(i -> new StockBranchInboundRequest.Item(i.sku(), i.quantity()))
                .toList();
        try {
            // 멱등키(soNumber)는 헤더로만, 바디엔 창고·항목만. outbound와 같은 soNumber라도 호출 종류가 달라 충돌 안 함(규약 §4.1).
            inventoryApiClient.branchInbound(command.soNumber(),
                    new StockBranchInboundRequest(command.warehouseCode(), items));
        } catch (RestClientResponseException e) {
            handleMovementError(e, command.warehouseCode(), command.soNumber(), "지점 입고");
        } catch (RestClientException e) {
            throw new ExternalServiceException("Inventory 지점 입고 호출 실패: soNumber=" + command.soNumber(), e);
        }
    }

    @Override
    public Map<String, StockInfo> findStocks(String warehouseCode, Collection<String> skus) {
        List<String> distinct = skus.stream().distinct().toList();
        try {
            StockBatchGetResponse resp = inventoryApiClient.batchGetStocks(
                    new StockBatchGetRequest(warehouseCode, distinct));
            List<StockBatchGetResponse.Item> content =
                    (resp != null && resp.content() != null) ? resp.content() : List.of();
            Map<String, StockInfo> found = new LinkedHashMap<>();
            for (StockBatchGetResponse.Item i : content) {
                found.put(i.sku(), toStockInfo(i));
            }
            // 계약: 요청한 모든 sku를 채운다. 응답에서 생략된(재고 행 없는) sku는 0(empty)으로 정규화(Mock과 동일 시맨틱).
            Map<String, StockInfo> result = new LinkedHashMap<>();
            for (String sku : distinct) {
                result.put(sku, found.getOrDefault(sku, StockInfo.empty(sku)));
            }
            return result;
        } catch (HttpClientErrorException.NotFound e) {
            throw new WarehouseNotFoundException(warehouseCode);   // 404 WAREHOUSE_NOT_FOUND → 도메인 의미
        } catch (RestClientException e) {
            throw new ExternalServiceException(
                    "Inventory 재고 배치 조회 실패: warehouseCode=" + warehouseCode, e);
        }
    }

    // status는 Inventory가 계산해 응답하므로(가용 ≤ 0 → NONE, 가용 < 안전 → SHORTAGE, 그 외 NORMAL) 그대로 받아 쓴다.
    private static StockInfo toStockInfo(StockBatchGetResponse.Item i) {
        return new StockInfo(i.sku(), i.currentStock(), i.availableStock(), i.safetyStock(), i.status());
    }

    /**
     * 출고/지점입고 응답의 4xx·5xx를 멱등 규약(§3)대로 분기한다.
     * <b>던지지 않고 반환하면</b> "이미 반영됨(멱등 백스톱) = 성공"을 뜻한다(호출부가 정상 종료).
     */
    private void handleMovementError(RestClientResponseException e,
                                     String warehouseCode, String soNumber, String action) {
        if (e.getStatusCode().is5xxServerError()) {
            // 5xx: 처리 여부 불명 → 503으로 끊고 같은 키 재시도 유도(규약 §2.5).
            throw new ExternalServiceException("Inventory " + action + " 5xx: soNumber=" + soNumber, e);
        }
        ProblemDetail pd = readProblem(e);
        String code = problemCode(pd);
        String detail = (pd != null && pd.getDetail() != null) ? pd.getDetail() : e.getMessage();

        // 멱등 백스톱: 같은 키가 다시 와도 이미 반영됨 → 성공 간주(규약 §3). 반환 = 성공.
        if (CODE_ALREADY_PROCESSED.equals(code)) {
            log.info("Inventory {} 멱등 replay(이미 반영됨) → 성공 간주: soNumber={}", action, soNumber);
            return;
        }
        // 처리 중(동시) → 503+Retry-After로 같은 키 백오프 재시도 유도(규약 §2.5/§3).
        if (CODE_CONCURRENT.equals(code)) {
            throw new ExternalServiceException(
                    "Inventory " + action + " 처리 중(동시 요청): soNumber=" + soNumber, e);
        }
        // 도메인 분기(규약 §3 도메인 코드) — 사용자에게 의미 있는 4xx로 변환.
        if (CODE_STOCK_NOT_FOUND.equals(code)) {
            throw new OutboundItemNotFoundException(detail);       // 404
        }
        if (CODE_WAREHOUSE_NOT_FOUND.equals(code)) {
            throw new WarehouseNotFoundException(warehouseCode);   // 422 SO_WAREHOUSE_NOT_FOUND
        }
        if (CODE_INSUFFICIENT.equals(code)) {
            throw new InsufficientStockException(detail);          // 422 (출고 가용 부족)
        }
        if (CODE_TYPE_MISMATCH.equals(code)) {
            throw new InvalidSalesOrderException(detail);          // 422 (창고 유형 불일치)
        }
        // 그 외 4xx(428 키 누락·422 키 불일치·400 검증/중복 sku 등)는 Sales 측 계약 위반 = 버그.
        // 재시도로 풀리지 않으므로 503으로 위장하지 않고 500(미처리)으로 드러낸다(규약 §2.5: 재시도 금지).
        throw new IllegalStateException(
                "Inventory " + action + " 예기치 못한 응답: status=" + e.getStatusCode()
                        + ", code=" + code + ", soNumber=" + soNumber + ", detail=" + detail);
    }

    private static ProblemDetail readProblem(RestClientResponseException e) {
        try {
            return e.getResponseBodyAs(ProblemDetail.class);
        } catch (Exception ignore) {
            return null;   // problem+json이 아니거나 파싱 불가 → code 없이 진행.
        }
    }

    private static String problemCode(ProblemDetail pd) {
        if (pd == null || pd.getProperties() == null) {
            return null;
        }
        Object code = pd.getProperties().get("code");
        return code != null ? code.toString() : null;
    }
}
