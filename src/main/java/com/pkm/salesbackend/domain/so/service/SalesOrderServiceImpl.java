package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderLineRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import com.pkm.salesbackend.domain.so.repository.SalesOrderRepository;
import com.pkm.salesbackend.global.common.PageResponse;
import com.pkm.salesbackend.domain.so.exception.ForbiddenRoleException;
import com.pkm.salesbackend.domain.so.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.domain.so.exception.ItemNotFoundException;
import com.pkm.salesbackend.domain.so.exception.SalesOrderNotFoundException;
import com.pkm.salesbackend.domain.so.exception.UserNotFoundException;
import com.pkm.salesbackend.domain.so.exception.WarehouseNotFoundException;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;
import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SalesOrderServiceImpl implements SalesOrderService {

    private static final int MAX_LINES = 50;

    private final Clock clock;
    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderLineRepository salesOrderLineRepository;
    private final SalesUserClient salesUserClient;
    private final SalesItemClient salesItemClient;
    private final SalesInventoryClient salesInventoryClient;

    @Override
    public PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable) {
        Page<SalesOrder> page = salesOrderRepository.findAll(pageable);
        return PageResponse.of(page.map(SalesOrderResponse::from));
    }

    @Override
    public SalesOrderFormResponse getCreateForm(String userSub) {
        // 발주 등록 폼 진입 — 요청자(지점 사용자)의 소속 창고를 서버가 결정해 미리 채운다 (생성과 동일 권한).
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, Set.of("BRANCH_STAFF", "BRANCH_MANAGER"), "발주 요청 등록은 지점 사용자만 가능합니다.");

        String fromWarehouseCode = user.tenancyId();
        WarehouseInfo warehouse = salesInventoryClient.findWarehouseByCode(fromWarehouseCode)
                .filter(w -> w.active())
                .orElseThrow(() -> new WarehouseNotFoundException(fromWarehouseCode));

        return new SalesOrderFormResponse(warehouse.code(), warehouse.name());
    }

    @Override
    public SalesOrderDetailResponse getSalesOrderDetail(String userSub, String soNumber) {
        // 지점용 상세 조회 — 지점 사용자만, 본인 소속 창고의 발주만 열람 가능.
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, Set.of("BRANCH_STAFF", "BRANCH_MANAGER"), "지점 발주 요청 조회는 지점 사용자만 가능합니다.");

        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new ForbiddenRoleException("본인 소속 창고의 발주 요청만 조회할 수 있습니다.");
        }

        List<SalesOrderLine> lines = salesOrderLineRepository.findBySoNumber(soNumber);

        // 라인별 재고(current/safety)는 출고 창고 기준으로 Inventory에서 일괄 조회.
        // skus가 비면 findStocks 계약(not empty) 위반이므로, 라인이 없을 땐 호출하지 않는다.
        Map<String, StockInfo> stockBySku = Map.of();
        if (!lines.isEmpty()) {
            Set<String> skus = lines.stream().map(SalesOrderLine::getSku).collect(Collectors.toSet());
            Map<String, StockInfo> fetched = salesInventoryClient.findStocks(order.getFromWarehouseCode(), skus);
            // 구현체가 부분 맵을 줘도 NPE 없도록 요청한 모든 sku를 0(DEFAULT)으로 정규화.
            Map<String, StockInfo> normalized = new HashMap<>();
            for (String sku : skus) {
                normalized.put(sku, fetched.getOrDefault(sku, new StockInfo(sku, 0, 0)));
            }
            stockBySku = normalized;
        }

        return SalesOrderDetailResponse.of(order, lines, stockBySku);
    }

    @Override
    @Transactional
    public SalesOrderResponse createSalesOrder(String userSub, SalesOrderCreateRequest request) {
        // 1. 요청자 정보 조회 — DRAFT는 BRANCH_STAFF·BRANCH_MANAGER만 가능
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, Set.of("BRANCH_STAFF", "BRANCH_MANAGER"), "임시저장은 지점 사용자만 가능합니다.");

        List<SalesOrderLineRequest> lines = request.lines() != null ? request.lines() : List.of();

        // 2. 출고 창고는 요청자 소속에서 도출 — tenancyId(=창고코드). 프론트가 임의 창고를 보낼 수 없게 서버가 결정.
        String fromWarehouseCode = user.tenancyId();

        // 3. 창고 존재·활성 검증 + 창고명 스냅샷 확보 (이력 테이블이므로 DRAFT 생성 시점에 백엔드가 직접 조회해 기록)
        WarehouseInfo warehouse = salesInventoryClient.findWarehouseByCode(fromWarehouseCode)
                .filter(w -> w.active())
                .orElseThrow(() -> new WarehouseNotFoundException(fromWarehouseCode));

        // 4. SKU 존재·활성 검증 + 부품 스냅샷 확보 (프론트가 보낸 값이 아닌, 백엔드가 직접 조회한 값으로 기록)
        Map<String, ItemInfo> itemMap = Map.of();
        if (!lines.isEmpty()) {
            Set<String> skus = lines.stream()
                    .map(SalesOrderLineRequest::sku)
                    .collect(Collectors.toSet());
            itemMap = salesItemClient.findBySkus(skus);

            for (String sku : skus) {
                if (!itemMap.containsKey(sku)) throw new ItemNotFoundException(sku);
                if (!itemMap.get(sku).active()) throw new InvalidSalesOrderException("비활성 부품은 주문할 수 없습니다: sku=" + sku);
            }
        }

        // 5. totalAmount 계산 (백엔드가 조회한 단가 기준)
        long totalAmount = 0L;
        for (SalesOrderLineRequest lineReq : lines) {
            totalAmount += (long) itemMap.get(lineReq.sku()).unitPrice() * lineReq.quantity();
        }

        // 6. soNumber 채번 및 SalesOrder 저장 (창고코드·창고명·totalAmount 스냅샷 포함)
        String soNumber = generateSoNumber();
        SalesOrder order = salesOrderRepository.save(
                SalesOrder.builder()
                        .soNumber(soNumber)
                        .fromWarehouseCode(fromWarehouseCode)
                        .fromWarehouseName(warehouse.name())
                        .totalAmount(totalAmount)
                        .note(request.note())
                        .build()
        );

        // 7. SalesOrderLine 저장 (sku·quantity + 부품 스냅샷)
        if (!lines.isEmpty()) {
            List<SalesOrderLine> orderLines = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) {
                SalesOrderLineRequest lineReq = lines.get(i);
                ItemInfo item = itemMap.get(lineReq.sku());
                orderLines.add(SalesOrderLine.builder()
                        .soNumber(soNumber)
                        .lineNo((long) (i + 1))
                        .sku(lineReq.sku())
                        .nameSnapshot(item.name())
                        .unitPriceSnapshot(item.unitPrice())
                        .unitSnapshot(item.unit())
                        .quantity(lineReq.quantity())
                        .build());
            }
            salesOrderLineRepository.saveAll(orderLines);
        }

        return SalesOrderResponse.from(order);
    }

    @Override
    @Transactional
    public SalesOrderResponse submitSalesOrder(String userSub, String soNumber) {
        // 1. 요청자 확인 — BRANCH_MANAGER만 가능
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, "BRANCH_MANAGER", "발주 요청 제출은 BRANCH_MANAGER만 가능합니다.");

        // 2. DRAFT 조회 및 상태 확인
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
        if (order.getStatus() != Status.DRAFT) {
            throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 제출할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
        }

        // 2-1. 창고 소속 검증 — 제출 매니저의 tenancyId(=창고코드)가 DRAFT의 출고 창고와 일치해야 함 (타 지점 DRAFT 제출 차단)
        if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new ForbiddenRoleException("본인 소속 창고의 발주 요청만 제출할 수 있습니다.");
        }

        // 3. 라인 검증 — 1개 이상, 50개 이하, SKU 중복 없음
        List<SalesOrderLine> lines = salesOrderLineRepository.findBySoNumber(order.getSoNumber());
        validateRequestedLines(lines);

        // 4. 부품 실시간 조회 — 활성 확인 + 스냅샷 채움
        Set<String> skus = lines.stream().map(SalesOrderLine::getSku).collect(Collectors.toSet());
        Map<String, ItemInfo> itemMap = salesItemClient.findBySkus(skus);
        for (String sku : skus) {
            if (!itemMap.containsKey(sku)) throw new ItemNotFoundException(sku);
            if (!itemMap.get(sku).active()) throw new InvalidSalesOrderException("비활성 부품은 주문할 수 없습니다: sku=" + sku);
        }
        lines.forEach(line -> {
            ItemInfo item = itemMap.get(line.getSku());
            line.applySnapshot(item.name(), item.unitPrice(), item.unit());
        });

        // 5. 창고명 실시간 조회 + totalAmount 계산 후 SalesOrder에 반영
        WarehouseInfo warehouse = salesInventoryClient.findWarehouseByCode(order.getFromWarehouseCode())
                .filter(w -> w.active())
                .orElseThrow(() -> new WarehouseNotFoundException(order.getFromWarehouseCode()));
        long totalAmount = lines.stream()
                .mapToLong(l -> (long) itemMap.get(l.getSku()).unitPrice() * l.getQuantity())
                .sum();
        order.applySubmitSnapshot(warehouse.name(), totalAmount);

        // 6. 상태 전환
        order.submit(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));

        return SalesOrderResponse.from(order);
    }

    // ── 역할 검증 ──────────────────────────────────────────────
    private void validateRole(UserInfo user, String requiredRole, String message) {
        if (!requiredRole.equals(user.role())) {
            throw new ForbiddenRoleException(message);
        }
    }

    private void validateRole(UserInfo user, Set<String> allowedRoles, String message) {
        if (!allowedRoles.contains(user.role())) {
            throw new ForbiddenRoleException(message);
        }
    }

    // ── REQUESTED 전용 비즈니스 규칙 검증 ───────────────────────
    private void validateRequestedLines(List<SalesOrderLine> lines) {
        if (lines.isEmpty()) {
            throw new InvalidSalesOrderException("발주 요청 제출 시 최소 1개의 품목이 필요합니다.");
        }
        if (lines.size() > MAX_LINES) {
            throw new InvalidSalesOrderException("발주 품목은 최대 " + MAX_LINES + "개까지 등록 가능합니다.");
        }

        Set<String> seen = new java.util.HashSet<>();
        for (SalesOrderLine line : lines) {
            if (!seen.add(line.getSku())) {
                throw new InvalidSalesOrderException("동일한 발주 내 중복된 부품(SKU)이 있습니다: " + line.getSku());
            }
        }
    }

    // ── soNumber 채번 ────────────────────────────────────────────
    private String generateSoNumber() {
        int year = Year.now().getValue();
        String prefix = "SO-" + year + "-";
        return salesOrderRepository.findLatestSoNumberByPrefix(prefix)
                .map(latest -> {
                    int seq = Integer.parseInt(latest.substring(prefix.length())) + 1;
                    return prefix + String.format("%04d", seq);
                })
                .orElse(prefix + "0001");
    }
}
