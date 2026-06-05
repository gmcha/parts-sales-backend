package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.domain.SalesOrder;
import com.pkm.salesbackend.domain.so.domain.SalesOrderLine;
import com.pkm.salesbackend.domain.so.domain.Status;
import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderLineRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import com.pkm.salesbackend.domain.so.repository.SalesOrderRepository;
import com.pkm.salesbackend.global.common.PageResponse;
import com.pkm.salesbackend.global.exception.ForbiddenRoleException;
import com.pkm.salesbackend.global.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.global.exception.ItemNotFoundException;
import com.pkm.salesbackend.global.exception.SalesOrderNotFoundException;
import com.pkm.salesbackend.global.exception.UserNotFoundException;
import com.pkm.salesbackend.global.exception.WarehouseNotFoundException;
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
    @Transactional
    public SalesOrderResponse createSalesOrder(String userSub, SalesOrderCreateRequest request) {
        // 1. 요청자 정보 조회 — DRAFT는 BRANCH_STAFF만 가능
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, "BRANCH_STAFF", "임시저장은 BRANCH_STAFF만 가능합니다.");

        List<SalesOrderLineRequest> lines = request.lines() != null ? request.lines() : List.of();

        // 2. 창고 존재·활성·이름 일치 검증
        WarehouseInfo warehouse = salesInventoryClient.findWarehouseByCode(request.fromWarehouseCode())
                .filter(w -> w.active())
                .orElseThrow(() -> new WarehouseNotFoundException(request.fromWarehouseCode()));

        if (!warehouse.name().equals(request.fromWarehouseName())) {
            throw new InvalidSalesOrderException(
                    "창고 코드와 이름이 일치하지 않습니다: code=" + request.fromWarehouseCode()
                    + ", 입력된 이름=" + request.fromWarehouseName()
                    + ", 실제 이름=" + warehouse.name());
        }

        // 3. 부품 정보 일괄 조회 (라인이 있을 때만)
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

        // 4. totalAmount 선계산
        Map<String, ItemInfo> finalItemMap = itemMap;
        long totalAmount = lines.stream()
                .mapToLong(l -> (long) finalItemMap.get(l.sku()).unitPrice() * l.quantity())
                .sum();

        // 5. soNumber 채번 및 SalesOrder 저장
        String soNumber = generateSoNumber();
        SalesOrder order = salesOrderRepository.save(
                SalesOrder.builder()
                        .soNumber(soNumber)
                        .fromWarehouseCode(request.fromWarehouseCode())
                        .fromWarehouseName(request.fromWarehouseName())
                        .note(request.note())
                        .totalAmount(totalAmount)
                        .build()
        );

        // 6. SalesOrderLine 저장
        if (!lines.isEmpty()) {
            List<SalesOrderLine> orderLines = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) {
                SalesOrderLineRequest lineReq = lines.get(i);
                ItemInfo item = finalItemMap.get(lineReq.sku());
                orderLines.add(SalesOrderLine.builder()
                        .soNumber(soNumber)
                        .lineNo((long) (i + 1))
                        .sku(item.sku())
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
    public SalesOrderResponse submitSalesOrder(String userSub, Long id) {
        // 1. 요청자 확인 — BRANCH_MANAGER만 가능
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, "BRANCH_MANAGER", "발주 요청 제출은 BRANCH_MANAGER만 가능합니다.");

        // 2. DRAFT 조회 및 상태 확인
        SalesOrder order = salesOrderRepository.findById(id)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: id=" + id));
        if (order.getStatus() != Status.DRAFT) {
            throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 제출할 수 있습니다: id=" + id + ", 현재 상태=" + order.getStatus());
        }

        // 3. 라인 검증 — 1개 이상, 50개 이하, SKU 중복 없음
        List<SalesOrderLine> lines = salesOrderLineRepository.findBySoNumber(order.getSoNumber());
        validateRequestedLines(lines);

        // 4. 부품 활성 여부 재확인
        Set<String> skus = lines.stream().map(SalesOrderLine::getSku).collect(Collectors.toSet());
        Map<String, ItemInfo> itemMap = salesItemClient.findBySkus(skus);
        for (String sku : skus) {
            if (!itemMap.containsKey(sku)) throw new ItemNotFoundException(sku);
            if (!itemMap.get(sku).active()) throw new InvalidSalesOrderException("비활성 부품은 주문할 수 없습니다: sku=" + sku);
        }

        // 5. 상태 전환
        order.submit(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));

        return SalesOrderResponse.from(order);
    }

    // ── 역할 검증 ──────────────────────────────────────────────
    private void validateRole(UserInfo user, String requiredRole, String message) {
        if (!requiredRole.equals(user.role())) {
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
