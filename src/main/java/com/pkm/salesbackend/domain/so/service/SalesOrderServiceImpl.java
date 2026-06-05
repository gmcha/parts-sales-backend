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

import java.time.LocalDateTime;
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
    public SalesOrderResponse createSalesOrder(String userSub, boolean submit, SalesOrderCreateRequest request) {
        // 1. 요청자 정보 조회
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));

        List<SalesOrderLineRequest> lines = request.lines() != null ? request.lines() : List.of();

        if (submit) {
            // REQUESTED: BRANCH_MANAGER만 가능
            validateRole(user, "BRANCH_MANAGER", "발주 요청 제출은 BRANCH_MANAGER만 가능합니다.");
            validateRequestedLines(lines);
        } else {
            // DRAFT: BRANCH_STAFF만 가능
            validateRole(user, "BRANCH_STAFF", "임시저장은 BRANCH_STAFF만 가능합니다.");
        }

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

        // 5. soNumber 채번
        String soNumber = generateSoNumber();

        // 6. 상태 결정
        Status status = submit ? Status.REQUESTED : Status.DRAFT;
        LocalDateTime requestedAt = submit ? LocalDateTime.now() : null;

        // 7. SalesOrder 저장
        SalesOrder order = salesOrderRepository.save(
                SalesOrder.builder()
                        .soNumber(soNumber)
                        .fromWarehouseCode(request.fromWarehouseCode())
                        .fromWarehouseName(request.fromWarehouseName())
                        .status(status)
                        .requestedBy(submit ? user.employeeNumber() : null)
                        .requestedName(submit ? user.name() : null)
                        .requestedAt(requestedAt)
                        .note(request.note())
                        .totalAmount(totalAmount)
                        .build()
        );

        // 8. SalesOrderLine 저장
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

    // ── 역할 검증 ──────────────────────────────────────────────
    private void validateRole(UserInfo user, String requiredRole, String message) {
        if (!requiredRole.equals(user.role())) {
            throw new ForbiddenRoleException(message);
        }
    }

    // ── REQUESTED 전용 비즈니스 규칙 검증 ───────────────────────
    private void validateRequestedLines(List<SalesOrderLineRequest> lines) {
        if (lines.isEmpty()) {
            throw new InvalidSalesOrderException("발주 요청 제출 시 최소 1개의 품목이 필요합니다.");
        }
        if (lines.size() > MAX_LINES) {
            throw new InvalidSalesOrderException("발주 품목은 최대 " + MAX_LINES + "개까지 등록 가능합니다.");
        }

        // SKU 중복 검사
        Set<String> seen = new java.util.HashSet<>();
        for (SalesOrderLineRequest line : lines) {
            if (!seen.add(line.sku())) {
                throw new InvalidSalesOrderException("동일한 발주 내 중복된 부품(SKU)이 있습니다: " + line.sku());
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
