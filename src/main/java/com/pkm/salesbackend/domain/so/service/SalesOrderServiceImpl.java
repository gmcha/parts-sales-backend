package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.domain.so.dto.BranchSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.HqSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.OrderItemStockResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderApproveRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderAvailabilityResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderLineRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderListResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderRejectRequest;
import com.pkm.salesbackend.domain.so.dto.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.dto.SalesOrderSearchCondition;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineAggregate;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import com.pkm.salesbackend.domain.so.repository.SalesOrderRepository;
import com.pkm.salesbackend.global.common.PageResponse;
import com.pkm.salesbackend.global.config.TimeConfig;
import com.pkm.salesbackend.global.idempotency.IdempotencyService;
import com.pkm.salesbackend.domain.so.exception.ForbiddenRoleException;
import com.pkm.salesbackend.domain.so.exception.InvalidRequestException;
import com.pkm.salesbackend.domain.so.exception.InvalidSalesOrderException;
import com.pkm.salesbackend.domain.so.exception.ItemNotFoundException;
import com.pkm.salesbackend.domain.so.exception.SalesOrderNotFoundException;
import com.pkm.salesbackend.domain.so.exception.UserNotFoundException;
import com.pkm.salesbackend.domain.so.exception.WarehouseNotFoundException;
import com.pkm.salesbackend.infrastructure.inventory.dto.InboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.OutboundCommand;
import com.pkm.salesbackend.infrastructure.inventory.dto.StockInfo;
import com.pkm.salesbackend.infrastructure.inventory.dto.WarehouseInfo;
import com.pkm.salesbackend.infrastructure.item.dto.ItemInfo;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final IdempotencyService idempotencyService;

    private static final int DEFAULT_RANGE_DAYS = 90;
    private static final long MAX_RANGE_DAYS = 365;

    @Override
    public PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable) {
        Page<SalesOrder> page = salesOrderRepository.findAll(pageable);
        return PageResponse.of(page.map(SalesOrderResponse::from));
    }

    @Override
    public PageResponse<SalesOrderListResponse> getSalesOrders(
            String userSub, SalesOrderSearchCondition condition, Pageable pageable) {

        SalesOrderSearchCondition cond = condition != null
                ? condition
                : new SalesOrderSearchCondition(null, null, null, null, null);

        // 0. 페이지 크기 화이트리스트 강제
        if (!ALLOWED_PAGE_SIZES.contains(pageable.getPageSize())) {
            throw new InvalidRequestException("페이지 크기는 " + ALLOWED_PAGE_SIZES + " 중 하나여야 합니다.");
        }

        // 1. 요청자 권한 → 조회 범위 결정 (지점은 자기 창고 강제, 본사는 전체 + 선택적 지점 필터)
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        String forcedWarehouseCode = null;
        String branchCodeFilter = null;
        List<Status> excludedStatuses;
        if (HQ_ROLES.contains(user.role())) {
            branchCodeFilter = cond.branchCode();            // 본사(ADMIN·HQ_*) — 전체 조회 + 선택적 지점 필터
            excludedStatuses = HQ_HIDDEN_STATUSES;           // 본사는 DRAFT(지점 임시저장)·CANCELED를 볼 수 없음
        } else if (BRANCH_ROLES.contains(user.role())) {
            forcedWarehouseCode = user.tenancyId();          // 지점 — 자기 창고로 강제, 파라미터 branchCode 무시
            excludedStatuses = List.of();
        } else {
            throw new ForbiddenRoleException("발주 요청 목록 조회 권한이 없습니다.");
        }

        // 2. 기간 — 기본 90일 전~오늘, 최대 365일
        LocalDate today = LocalDate.now(clock);
        LocalDate endDate = cond.endDate() != null ? cond.endDate() : today;
        LocalDate startDate = cond.startDate() != null ? cond.startDate() : endDate.minusDays(DEFAULT_RANGE_DAYS);
        if (startDate.isAfter(endDate)) {
            throw new InvalidRequestException("조회 시작일이 종료일보다 늦습니다.");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_RANGE_DAYS) {
            throw new InvalidRequestException("조회 기간은 최대 " + MAX_RANGE_DAYS + "일까지 가능합니다.");
        }
        // 시각의 단일 소스(TimeConfig.KST = Asia/Seoul) 재사용 — 고정 offset이 아니라 zone 규칙으로 변환.
        OffsetDateTime startInclusive = startDate.atStartOfDay(TimeConfig.KST).toOffsetDateTime();
        OffsetDateTime endExclusive = endDate.plusDays(1).atStartOfDay(TimeConfig.KST).toOffsetDateTime();

        // 3. 검색 조건 정리 + 페이징 조회
        // 정렬은 서버 고정 — 최신순(updatedAt DESC)만 지원. 클라이언트가 보낸 sort는 무시하고
        // page/size만 받아들인다. (정렬 옵션 확장 시 화이트리스트로 풀 예정)
        // id DESC를 tie-breaker로 둬, updatedAt이 동일할 때도 페이지 간 순서가 결정적이게 한다(중복/누락 방지).
        Pageable fixedPageable = PageRequest.of(
                pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "updatedAt", "id"));

        // 창고 한정: 지점은 강제 코드, 본사는 선택적 지점 필터. 둘 다 없으면 null(전체).
        String warehouseCode = forcedWarehouseCode != null
                ? forcedWarehouseCode
                : (branchCodeFilter != null && !branchCodeFilter.isBlank() ? branchCodeFilter : null);

        // 선택 조건은 "없으면 null"로 넘겨 쿼리에서 무시되게 한다(빈 리스트도 null로).
        String keywordPattern = toKeywordPattern(cond.keyword());
        List<Status> statusFilter = isEmpty(cond.statuses()) ? null : cond.statuses();
        List<Status> excludedFilter = isEmpty(excludedStatuses) ? null : excludedStatuses;

        Page<SalesOrder> page = salesOrderRepository.search( // 동적쿼리 제거 (JPQL로 대체)
                keywordPattern, statusFilter, warehouseCode, excludedFilter,
                startInclusive, endExclusive, fixedPageable);

        // 4. 라인 집계(itemCount·totalQuantity) — 페이지 soNumber들만 1쿼리로
        List<String> soNumbers = page.getContent().stream().map(SalesOrder::getSoNumber).toList();
        Map<String, SalesOrderLineAggregate> aggMap = soNumbers.isEmpty()
                ? Map.of()
                : salesOrderLineRepository.aggregateBySoNumbers(soNumbers).stream()
                        .collect(Collectors.toMap(SalesOrderLineAggregate::getSoNumber, a -> a));

        Page<SalesOrderListResponse> mapped = page.map(o -> {
            SalesOrderLineAggregate agg = aggMap.get(o.getSoNumber());
            long itemCount = agg != null ? agg.getItemCount() : 0L;
            long totalQuantity = agg != null ? agg.getTotalQuantity() : 0L;
            return SalesOrderListResponse.of(o, itemCount, totalQuantity);
        });
        return PageResponse.of(mapped);
    }

    @Override
    public SalesOrderFormResponse getCreateForm(String userSub) {
        // 발주 등록 폼 진입 — 요청자(지점 사용자)의 소속 창고를 서버가 결정해 미리 채운다 (생성과 동일 권한).
        UserInfo user = requireBranchUser(userSub, "발주 요청 등록은 지점 사용자만 가능합니다.");
        WarehouseInfo warehouse = resolveActiveWarehouse(user.tenancyId());

        return new SalesOrderFormResponse(warehouse.code(), warehouse.name());
    }

    @Override
    public OrderItemStockResponse getFormItemStock(String userSub, String sku, String warehouseCode) {
        // 발주 폼 아이템 선택 — 지점 사용자(BRANCH_*)만, 본인 소속 창고 재고만 조회한다.
        UserInfo user = requireBranchUser(userSub, "발주 아이템 조회는 지점 사용자만 가능합니다.");

        // 본인 소속 창고(tenancyId=창고코드) 외의 재고는 조회 불가. 프론트가 임의 창고를 넘기지 못하게 서버가 강제.
        // 비교 수신자는 항상 non-null인 warehouseCode(필수 @RequestParam) — tenancyId가 null이어도
        // NPE(500) 대신 불일치 → 403으로 떨어지게 한다(소속 없는 사용자는 어떤 창고도 접근 불가).
        if (!warehouseCode.equals(user.tenancyId())) {
            throw new ForbiddenRoleException("본인 소속 창고의 재고만 조회할 수 있습니다.");
        }

        // 1. 부품 정보 — 배치 클라이언트를 단건(singleton)으로 재사용. 없으면 422(SO_ITEM_NOT_FOUND).
        ItemInfo item = salesItemClient.findBySkus(List.of(sku)).get(sku);
        if (item == null) {
            throw new ItemNotFoundException(sku);
        }

        // 2. 소속 창고 재고 — findStocks 계약상 요청한 sku는 항상 채워지지만(없으면 0) 방어적으로 처리.
        StockInfo stock = salesInventoryClient.findStocks(warehouseCode, List.of(sku))
                .getOrDefault(sku, StockInfo.empty(sku));

        return OrderItemStockResponse.of(warehouseCode, item, stock);
    }

    @Override
    public SalesOrderDetailResponse getSalesOrderDetail(String userSub, String soNumber, boolean includeStock) {
        // 상세 조회 — 로그인 사용자면 접근하되, 데이터 범위는 목록(getSalesOrders)과 동일하게 권한별로 제한한다.
        //   본사(ADMIN·HQ_*): 전체 열람 / 지점(BRANCH_*): 자기 소속 창고(tenancyId)의 발주만.
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));

        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        if (BRANCH_ROLES.contains(user.role())) {
            // 지점은 타 지점 발주를 soNumber만 바꿔 들여다보지 못하도록 자기 창고로 한정.
            // Tenancy 위반은 403이 아니라 404로 은닉한다(리소스 존재 사실 노출 방지 — 에러표준 §4).
            // 메시지도 일반 not-found와 동일하게 맞춰 "존재하지만 권한 없음"과 "없음"을 구분 불가능하게 한다.
            if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
                throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
            }
        } else if (!HQ_ROLES.contains(user.role())) {
            throw new ForbiddenRoleException("발주 요청 상세 조회 권한이 없습니다.");
        }

        // 연관관계로 라인 조회 — 같은 트랜잭션 안에서 LAZY 로딩된다.
        List<SalesOrderLine> lines = order.getLines();

        // 라인별 재고(current/safety)는 출고 창고 기준으로 Inventory에서 일괄 조회.
        // includeStock=false면 Inventory를 호출하지 않고 빈 맵을 넘긴다 → 응답 stock은 null.
        // skus가 비면 findStocks 계약(not empty) 위반이므로, 라인이 없을 땐 호출하지 않는다.
        Map<String, StockInfo> stockBySku = Map.of();
        if (includeStock && !lines.isEmpty()) {
            Set<String> skus = lines.stream().map(SalesOrderLine::getSku).collect(Collectors.toSet());
            Map<String, StockInfo> fetched = salesInventoryClient.findStocks(order.getFromWarehouseCode(), skus);
            // 구현체가 부분 맵을 줘도 NPE 없도록 요청한 모든 sku를 0(DEFAULT)으로 정규화.
            Map<String, StockInfo> normalized = new HashMap<>();
            for (String sku : skus) {
                normalized.put(sku, fetched.getOrDefault(sku, StockInfo.empty(sku)));
            }
            stockBySku = normalized;
        }

        return SalesOrderDetailResponse.of(order, lines, stockBySku);
    }

    @Override
    public SalesOrderAvailabilityResponse checkAvailability(String userSub, String soNumber, String warehouseCode) {
        // 발주 승인 결정 지원용 점검 — 본사 의사결정자(ADMIN·HQ_MANAGER)만. (승인과 동일 권한)
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, HQ_DECISION_ROLES, "발주 가용성 점검은 ADMIN 또는 HQ_MANAGER만 가능합니다.");

        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        // 점검 대상 창고 존재·활성 검증 — 없거나 비활성이면 422(SO_WAREHOUSE_NOT_FOUND). 승인 플로우와 동일.
        WarehouseInfo warehouse = resolveActiveWarehouse(warehouseCode);

        // 라인 sku별 요청 수량 집계 — 라인 순서 보존(LinkedHashMap), 중복 sku는 방어적으로 합산.
        Map<String, Integer> requestedBySku = new LinkedHashMap<>();
        order.getLines().stream()
                .sorted(Comparator.comparing(SalesOrderLine::getLineNo))
                .forEach(line -> requestedBySku.merge(line.getSku(), line.getQuantity(), Integer::sum));

        // 재고 일괄 조회 — 라인이 없으면 findStocks 계약(skus not empty) 위반이므로 호출하지 않는다.
        Map<String, StockInfo> stockBySku = requestedBySku.isEmpty()
                ? Map.of()
                : salesInventoryClient.findStocks(warehouse.code(), requestedBySku.keySet());

        List<SalesOrderAvailabilityResponse.Line> content = new ArrayList<>();
        int shortageLineCount = 0;
        int totalShortageQuantity = 0;
        for (Map.Entry<String, Integer> entry : requestedBySku.entrySet()) {
            String sku = entry.getKey();
            int requested = entry.getValue();
            // batch-get이 생략한 재고행 없는 sku는 가용 0으로 정규화.
            int available = stockBySku.getOrDefault(sku, StockInfo.empty(sku)).availableStock();
            int shortage = Math.max(requested - available, 0);   // 판정 기준은 가용재고(현재고 아님).
            boolean approvableLine = shortage == 0;
            if (!approvableLine) {
                shortageLineCount++;
                totalShortageQuantity += shortage;
            }
            content.add(new SalesOrderAvailabilityResponse.Line(
                    sku, requested, available,
                    approvableLine
                            ? SalesOrderAvailabilityResponse.Availability.APPROVABLE
                            : SalesOrderAvailabilityResponse.Availability.SHORTAGE,
                    shortage));
        }

        SalesOrderAvailabilityResponse.Summary summary = new SalesOrderAvailabilityResponse.Summary(
                shortageLineCount, totalShortageQuantity, shortageLineCount == 0);
        return new SalesOrderAvailabilityResponse(warehouse.code(), content, summary);
    }

    @Override
    @Transactional
    public SalesOrderResponse createSalesOrder(String userSub, SalesOrderCreateRequest request) {
        // 1. 요청자 정보 조회 — DRAFT는 BRANCH_STAFF·BRANCH_MANAGER만 가능
        UserInfo user = requireBranchUser(userSub, "임시저장은 지점 사용자만 가능합니다.");

        List<SalesOrderLineRequest> lines = request.lines() != null ? request.lines() : List.of();

        // 2. 출고 창고는 요청자 소속에서 도출 — tenancyId(=창고코드). 프론트가 임의 창고를 보낼 수 없게 서버가 결정.
        String fromWarehouseCode = user.tenancyId();

        // 3. 창고 존재·활성 검증 + 창고명 스냅샷 확보 (이력 테이블이므로 DRAFT 생성 시점에 백엔드가 직접 조회해 기록)
        WarehouseInfo warehouse = resolveActiveWarehouse(fromWarehouseCode);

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

        // 6. soNumber 채번 및 SalesOrder 생성 (창고코드·창고명·totalAmount 스냅샷 포함)
        String soNumber = generateSoNumber();
        SalesOrder order = SalesOrder.builder()
                .soNumber(soNumber)
                .fromWarehouseCode(fromWarehouseCode)
                .fromWarehouseName(warehouse.name())
                .totalAmount(totalAmount)
                .note(request.note())
                .draftAt(OffsetDateTime.now(clock))
                .draftBy(user.employeeNumber())
                .draftName(user.name())
                .build();

        // 7. 라인 추가 (sku·quantity + 부품 스냅샷) — 연관관계로 묶어두면 8.의 save에서 cascade로 함께 저장된다.
        for (int i = 0; i < lines.size(); i++) {
            SalesOrderLineRequest lineReq = lines.get(i);
            ItemInfo item = itemMap.get(lineReq.sku());
            order.addLine(SalesOrderLine.builder()
                    .lineNo((long) (i + 1))
                    .sku(lineReq.sku())
                    .nameSnapshot(item.name())
                    .unitPriceSnapshot(item.unitPrice())
                    .unitSnapshot(item.unit())
                    .quantity(lineReq.quantity())
                    .build());
        }

        // 8. 발주 저장 — cascade=ALL이라 라인도 함께 INSERT된다.
        salesOrderRepository.save(order);

        return SalesOrderResponse.from(order);
    }

    @Override
    @Transactional
    public SalesOrderResponse updateDraft(String userSub, String soNumber, SalesOrderCreateRequest request) {
        // 1. 요청자 — 생성과 동일하게 지점 사용자(BRANCH_*)만
        UserInfo user = requireBranchUser(userSub, "임시저장 수정은 지점 사용자만 가능합니다.");

        // 2. 대상 DRAFT 조회 + 소속·상태 검증 (타 지점 DRAFT 수정 차단)
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
        // Tenancy 위반은 404로 은닉(에러표준 §4) — 상태(422)·권한(403) 오류보다 먼저 검사해
        // 타 지점 발주의 존재·상태가 새지 않게 한다(예: 422 "현재 상태=REQUESTED"로 존재가 노출되는 것을 차단).
        if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
        }
        if (order.getStatus() != Status.DRAFT) {
            throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 수정할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
        }

        List<SalesOrderLineRequest> reqLines = request.lines() != null ? request.lines() : List.of();

        // 3. 기존 라인 스냅샷 재사용 맵 — 수정되지 않는(기존에 있던) sku는 스냅샷을 새로 조회하지 않는다.
        //    아래 6.에서 컬렉션을 비우므로, 스냅샷 참조용으로 현재 라인들을 복사해 둔다.
        List<SalesOrderLine> existing = new ArrayList<>(order.getLines());
        Map<String, SalesOrderLine> existingBySku = existing.stream()
                .collect(Collectors.toMap(SalesOrderLine::getSku, l -> l, (a, b) -> a));

        // 4. 신규 sku만 부품 조회 — 새로 들어온 라인만 존재·활성 검증 + 스냅샷 확보
        Set<String> newSkus = reqLines.stream()
                .map(SalesOrderLineRequest::sku)
                .filter(sku -> !existingBySku.containsKey(sku))
                .collect(Collectors.toSet());
        Map<String, ItemInfo> itemMap = Map.of();
        if (!newSkus.isEmpty()) {
            itemMap = salesItemClient.findBySkus(newSkus);
            for (String sku : newSkus) {
                if (!itemMap.containsKey(sku)) throw new ItemNotFoundException(sku);
                if (!itemMap.get(sku).active()) throw new InvalidSalesOrderException("비활성 부품은 주문할 수 없습니다: sku=" + sku);
            }
        }

        // 5. 라인 재구성 — 기존 sku는 기존 스냅샷 재사용(가격/명/단위), 신규 sku는 조회한 스냅샷 사용.
        //    totalAmount는 전 라인의 스냅샷 단가 × 수량으로 정확히 재계산한다.
        List<SalesOrderLine> newLines = new ArrayList<>();
        long totalAmount = 0L;
        for (int i = 0; i < reqLines.size(); i++) {
            SalesOrderLineRequest lineReq = reqLines.get(i);
            SalesOrderLine prev = existingBySku.get(lineReq.sku());
            String nameSnapshot;
            int unitPriceSnapshot;
            String unitSnapshot;
            if (prev != null) {
                nameSnapshot = prev.getNameSnapshot();
                unitPriceSnapshot = prev.getUnitPriceSnapshot();
                unitSnapshot = prev.getUnitSnapshot();
            } else {
                ItemInfo item = itemMap.get(lineReq.sku());
                nameSnapshot = item.name();
                unitPriceSnapshot = item.unitPrice();
                unitSnapshot = item.unit();
            }
            newLines.add(SalesOrderLine.builder()
                    .lineNo((long) (i + 1))
                    .sku(lineReq.sku())
                    .nameSnapshot(nameSnapshot)
                    .unitPriceSnapshot(unitPriceSnapshot)
                    .unitSnapshot(unitSnapshot)
                    .quantity(lineReq.quantity())
                    .build());
            totalAmount += (long) unitPriceSnapshot * lineReq.quantity();
        }

        // 6. 기존 라인 전체 교체
        // (sales_order_id, line_no) UNIQUE 제약이 있어, 한 flush 안에서 INSERT(신규)가 DELETE(기존)보다 먼저 실행되면
        // line_no가 겹쳐 충돌한다. 기존 라인을 비우고 먼저 flush해 DELETE를 DB에 반영한 뒤 신규 라인을 추가한다.
        order.clearLines();
        salesOrderRepository.flush();
        newLines.forEach(order::addLine);

        // 7. 헤더 갱신(note·totalAmount·draft 행위자) + 라인만 바뀌어도 updatedAt이 갱신되도록 명시적 touch.
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.updateDraft(request.note(), totalAmount, user.employeeNumber(), user.name(), now);
        order.touch(now);

        return SalesOrderResponse.from(order);
    }

    @Override
    @Transactional
    public SalesOrderResponse submitSalesOrder(String userSub, String soNumber) {
        // 1. 요청자 확인
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));

        // 2. 대상 조회.
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        // 3. Tenancy 위반은 404로 은닉(에러표준 §4) — 권한(403)·상태(422) 오류보다 먼저 검사한다.
        //    지점 사용자가 타 지점 발주에 접근하면, 그 발주의 존재·상태를 노출하지 않도록 "없음"과 동일하게 응답한다.
        //    (HQ 등 비-지점 사용자는 tenancy 대상이 아니므로 건너뛰고 아래 역할 게이트에서 403으로 거른다.)
        if (BRANCH_ROLES.contains(user.role())
                && !order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
        }

        // 4. 제출 권한 — BRANCH_MANAGER만 가능. (자기 지점 발주에 한해 403이 노출된다)
        validateRole(user, "BRANCH_MANAGER", "발주 요청 제출은 BRANCH_MANAGER만 가능합니다.");

        // 5. 상태 확인 — DRAFT만 제출 가능.
        if (order.getStatus() != Status.DRAFT) {
            throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 제출할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
        }

        // 3. 라인 검증 — 1개 이상, 50개 이하, SKU 중복 없음
        List<SalesOrderLine> lines = order.getLines();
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
        WarehouseInfo warehouse = resolveActiveWarehouse(order.getFromWarehouseCode());
        long totalAmount = lines.stream()
                .mapToLong(l -> (long) itemMap.get(l.getSku()).unitPrice() * l.getQuantity())
                .sum();
        order.applySubmitSnapshot(warehouse.name(), totalAmount);

        // 6. 상태 전환
        order.submit(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));

        return SalesOrderResponse.from(order);
    }

    @Override
    @Transactional
    public SalesOrderResponse approveSalesOrder(String userSub, String soNumber,
                                                SalesOrderApproveRequest request, String idempotencyKey) {
        // 0. 멱등성(§11) — 위험 명령(출고). 키 누락=428, 완료 재요청=원응답 replay, in-flight=409, payload 불일치=422.
        //    fingerprint에 userSub를 묶어 다른 사용자가 같은 키로 남의 응답을 replay하지 못하게 한다.
        String fp = idempotencyService.fingerprint(
                userSub, "PATCH", "/api/sales-orders/" + soNumber + "/approve", request);
        Optional<SalesOrderResponse> replay =
                idempotencyService.beginOrReplay(idempotencyKey, fp, SalesOrderResponse.class);
        if (replay.isPresent()) {
            return replay.get();
        }
        try {
            return doApprove(userSub, soNumber, request, idempotencyKey);
        } catch (RuntimeException e) {
            idempotencyService.abort(idempotencyKey);   // 실패 → IN_PROGRESS 제거(재시도 깨끗)
            throw e;
        }
    }

    private SalesOrderResponse doApprove(String userSub, String soNumber,
                                         SalesOrderApproveRequest request, String idempotencyKey) {
        // 1. 요청자 — 본사 ADMIN·HQ_MANAGER만 승인 가능. (HQ_STAFF·지점 불가)
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, HQ_DECISION_ROLES, "발주 요청 승인은 ADMIN 또는 HQ_MANAGER만 가능합니다.");

        // 2. 대상 조회 + 상태 검증 — REQUESTED만 승인 가능.
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
        if (order.getStatus() != Status.REQUESTED) {
            throw new InvalidSalesOrderException(
                    "REQUESTED 상태인 발주 요청만 승인할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
        }

        // 3. 출고 창고(toWarehouse) 존재·활성 검증 — 이름도 백엔드가 조회한 값(스냅샷)으로 기록.
        WarehouseInfo toWarehouse = resolveActiveWarehouse(request.toWarehouseCode());

        // 4. 라인 sku별 필요 수량 집계 (제출 시 sku 중복은 막혀 있으나 방어적으로 합산).
        List<SalesOrderLine> lines = order.getLines();
        if (lines.isEmpty()) {
            throw new InvalidSalesOrderException("승인할 발주 요청에 품목이 없습니다: soNumber=" + soNumber);
        }
        Map<String, Integer> requiredBySku = new HashMap<>();
        for (SalesOrderLine line : lines) {
            requiredBySku.merge(line.getSku(), line.getQuantity(), Integer::sum);
        }

        // 5. Inventory 출고 처리(재고 차감) — all-or-nothing. soNumber는 재시도 멱등키.
        //    재고 충분성은 Inventory가 단일 진실원본으로 검증한다(여기서 선검증하지 않아 타 도메인 호출·결합을 줄임).
        //    실패 분기는 Inventory 응답을 클라이언트가 예외로 변환: 미취급(행 없음) → 404, 가용 부족 → 422. 예외 시 전체 롤백.
        //
        //    ⚠️ 알려진 리스크 (dual-write / 분산 트랜잭션 정합성):
        //    @Transactional은 로컬(Sales) DB만 롤백하며, 이미 끝난 Inventory 차감은 되돌리지 못한다.
        //    아래 출고 호출이 성공한 뒤 본 트랜잭션 커밋이 실패하면(낙관적 락 충돌·DB 오류 등)
        //    "Inventory는 차감됐는데 주문은 REQUESTED로 남는" 불일치가 발생할 수 있다.
        //    soNumber 멱등키는 재시도 시 중복 차감을 막아줄 뿐, 불일치 자체를 막지는 못한다.
        //    실연동 시 보상 트랜잭션(출고 취소 호출)·Outbox·정합성 점검 배치 중 하나로 보강 필요.
        List<OutboundCommand.Item> items = requiredBySku.entrySet().stream()
                .map(e -> new OutboundCommand.Item(e.getKey(), e.getValue()))
                .toList();
        salesInventoryClient.requestOutbound(new OutboundCommand(toWarehouse.code(), soNumber, items));

        // 6. 출고 성공 → SHIPPED 전이 + approved*·shippedAt·toWarehouse 스냅샷 기록.
        order.approve(toWarehouse.code(), toWarehouse.name(),
                user.employeeNumber(), user.name(), OffsetDateTime.now(clock));

        // 7. 멱등 레코드 COMPLETED + 응답 저장(같은 트랜잭션 → 상태 전이와 원자적 커밋).
        SalesOrderResponse response = SalesOrderResponse.from(order);
        idempotencyService.complete(idempotencyKey, 200, response);
        return response;
    }

    @Override
    @Transactional
    public SalesOrderResponse deliverSalesOrder(String userSub, String soNumber, String idempotencyKey) {
        // 0. 멱등성(§11) — 위험 명령(입고). body 없는 명령이라 fingerprint는 caller+method+path.
        //    userSub를 묶어 cross-principal replay를 차단한다.
        String fp = idempotencyService.fingerprint(
                userSub, "PATCH", "/api/sales-orders/" + soNumber + "/deliver", null);
        Optional<SalesOrderResponse> replay =
                idempotencyService.beginOrReplay(idempotencyKey, fp, SalesOrderResponse.class);
        if (replay.isPresent()) {
            return replay.get();
        }
        try {
            return doDeliver(userSub, soNumber, idempotencyKey);
        } catch (RuntimeException e) {
            idempotencyService.abort(idempotencyKey);
            throw e;
        }
    }

    private SalesOrderResponse doDeliver(String userSub, String soNumber, String idempotencyKey) {
        // 1. 요청자 — 지점 사용자(BRANCH_*)만 입고 등록 가능.
        UserInfo user = requireBranchUser(userSub, "입고 등록은 지점 사용자만 가능합니다.");

        // 2. 대상 조회.
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        // 3. 본인 소속 창고(=요청 지점)의 발주만 입고 등록 가능 — 타 지점 발주 입고 차단.
        // Tenancy 위반은 404로 은닉(에러표준 §4).
        if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
        }

        // 4. 라인 sku별 수량 집계 (전량 도착 가정 — 주문 수량 그대로 입고).
        List<SalesOrderLine> lines = order.getLines();
        Map<String, Integer> inboundBySku = new HashMap<>();
        for (SalesOrderLine line : lines) {
            inboundBySku.merge(line.getSku(), line.getQuantity(), Integer::sum);
        }

        // 5. Inventory 지점 입고 처리(수령 지점 창고 재고 +) — all-or-nothing. soNumber는 재시도 멱등키.
        //    출고(approve)와 대칭: 출고는 toWarehouse −, 입고는 fromWarehouse(=수령 지점) +.
        //    ⚠️ 알려진 리스크 (dual-write): approve와 동일하게 외부 입고 성공 후 본 트랜잭션 커밋이 실패하면
        //    "지점 재고는 +됐는데 주문은 SHIPPED로 남는" 불일치 가능. 실연동 시 보상·Outbox·정합성 배치로 보강 필요.
        List<InboundCommand.Item> items = inboundBySku.entrySet().stream()
                .map(e -> new InboundCommand.Item(e.getKey(), e.getValue()))
                .toList();
        salesInventoryClient.requestInbound(new InboundCommand(order.getFromWarehouseCode(), soNumber, items));

        // 6. 입고 성공 → SHIPPED → DELIVERED 전이 + 전 라인 완전 충족 + received* 스냅샷. (상태 검증은 엔티티가 수행)
        order.deliver(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));

        // 7. 멱등 레코드 COMPLETED + 응답 저장(같은 트랜잭션 → 상태 전이와 원자적 커밋).
        SalesOrderResponse response = SalesOrderResponse.from(order);
        idempotencyService.complete(idempotencyKey, 200, response);
        return response;
    }

    @Override
    public HqSalesOrderKpiResponse getHqKpis(String userSub) {
        // 본사(ADMIN·HQ_*)만 조회 가능. 전 지점 전역 집계.
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        if (!HQ_ROLES.contains(user.role())) {
            throw new ForbiddenRoleException("본사 권한이 필요합니다.");
        }

        long totalActiveCount = salesOrderRepository.countByStatusNotIn(KPI_INACTIVE_STATUSES);
        long pendingApprovalCount = salesOrderRepository.countByStatus(Status.REQUESTED);
        return new HqSalesOrderKpiResponse(totalActiveCount, pendingApprovalCount);
    }

    @Override
    public BranchSalesOrderKpiResponse getBranchKpis(String userSub) {
        // 지점(BRANCH_*)만 조회 가능 — 자기 소속 창고(tenancyId) 발주만 집계.
        UserInfo user = requireBranchUser(userSub, "지점 발주 KPI 조회는 지점 사용자만 가능합니다.");
        String warehouseCode = user.tenancyId();

        long totalActiveCount = salesOrderRepository
                .countByFromWarehouseCodeAndStatusNotIn(warehouseCode, BRANCH_KPI_INACTIVE_STATUSES);
        long pendingApprovalCount = salesOrderRepository
                .countByFromWarehouseCodeAndStatus(warehouseCode, Status.REQUESTED);
        long pendingArrivalCount = salesOrderRepository
                .countByFromWarehouseCodeAndStatus(warehouseCode, Status.SHIPPED);
        return new BranchSalesOrderKpiResponse(totalActiveCount, pendingApprovalCount, pendingArrivalCount);
    }

    @Override
    @Transactional
    public void deleteDraft(String userSub, String soNumber) {
        // 1. 요청자 — 지점 사용자(BRANCH_*)만 삭제 가능.
        UserInfo user = requireBranchUser(userSub, "발주 요청 삭제는 지점 사용자만 가능합니다.");

        // 2. 대상 조회.
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        // 3. 본인 소속 창고의 발주만 — 타 지점 발주 삭제 차단.
        // Tenancy 위반은 404로 은닉(에러표준 §4).
        if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
        }

        // 4. DRAFT만 삭제 가능 — 제출 이후 단계는 이력이므로 삭제 금지.
        if (order.getStatus() != Status.DRAFT) {
            throw new InvalidSalesOrderException(
                    "DRAFT 상태인 발주 요청만 삭제할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
        }

        // 5. 삭제 — cascade=ALL + orphanRemoval로 연관 SalesOrderLine도 함께 삭제된다.
        salesOrderRepository.delete(order);
    }

    @Override
    @Transactional
    public SalesOrderResponse cancelSalesOrder(String userSub, String soNumber) {
        // 1. 요청자 조회.
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));

        // 2. 대상 조회.
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        // 3. Tenancy 위반은 404로 은닉(에러표준 §4) — 권한(403)보다 먼저 검사해 타 지점 발주 존재를 노출하지 않는다.
        //    (HQ 등 비-지점 사용자는 tenancy 대상이 아니므로 건너뛰고 아래 역할 게이트에서 403으로 거른다.)
        if (BRANCH_ROLES.contains(user.role())
                && !order.getFromWarehouseCode().equals(user.tenancyId())) {
            throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
        }

        // 4. 취소 권한 — BRANCH_MANAGER만 가능. (자기 지점 발주에 한해 403이 노출된다)
        validateRole(user, "BRANCH_MANAGER", "발주 요청 취소는 BRANCH_MANAGER만 가능합니다.");

        // 5. REQUESTED → CANCELED 전이 + canceled* 스냅샷. (상태 검증은 엔티티가 수행)
        order.cancel(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));

        return SalesOrderResponse.from(order);
    }

    @Override
    @Transactional
    public SalesOrderResponse rejectSalesOrder(String userSub, String soNumber, SalesOrderRejectRequest request) {
        // 1. 요청자 — 본사 ADMIN·HQ_MANAGER만 거절 가능(승인과 동일 권한). 본사는 전 지점 대상.
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, HQ_DECISION_ROLES, "발주 요청 거절은 ADMIN 또는 HQ_MANAGER만 가능합니다.");

        // 2. 대상 조회.
        SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));

        // 3. REQUESTED → REJECTED 전이 + rejected*·거절 사유(rejectCause·rejectNote) 기록. (상태 검증은 엔티티가 수행)
        order.reject(user.employeeNumber(), user.name(),
                request.rejectCause(), request.rejectNote(), OffsetDateTime.now(clock));

        return SalesOrderResponse.from(order);
    }

    // ── 공통 해소 헬퍼 ─────────────────────────────────────────
    private static final Set<String> BRANCH_ROLES = Set.of("BRANCH_STAFF", "BRANCH_MANAGER");
    private static final Set<String> HQ_ROLES = Set.of("ADMIN", "HQ_MANAGER", "HQ_STAFF");
    // 본사 의사결정(승인/거절) 권한 — REQUESTED를 SHIPPED 또는 REJECTED로 전이.
    private static final Set<String> HQ_DECISION_ROLES = Set.of("ADMIN", "HQ_MANAGER");
    // 본사 KPI 활성 발주 집계에서 제외할 상태.
    private static final List<Status> KPI_INACTIVE_STATUSES = List.of(Status.DRAFT, Status.CANCELED, Status.REJECTED);
    // 지점 KPI 전체 발주 집계에서 제외할 상태 (본사와 달리 DRAFT는 포함).
    private static final List<Status> BRANCH_KPI_INACTIVE_STATUSES = List.of(Status.CANCELED, Status.REJECTED);
    private static final List<Status> HQ_HIDDEN_STATUSES = List.of(Status.DRAFT, Status.CANCELED);
    private static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 20, 50);

    /** 요청자를 조회하고 지점 사용자 권한을 검증한다. forbiddenMessage는 호출 맥락별로 전달. */
    private UserInfo requireBranchUser(String userSub, String forbiddenMessage) {
        UserInfo user = salesUserClient.findBySub(userSub)
                .orElseThrow(() -> new UserNotFoundException(userSub));
        validateRole(user, BRANCH_ROLES, forbiddenMessage);
        return user;
    }

    // ── 검색 조건 헬퍼 ─────────────────────────────────────────
    private static boolean isEmpty(List<?> list) {
        return list == null || list.isEmpty();
    }

    /**
     * 키워드를 LIKE 패턴으로 변환 — 소문자화 + 특수문자 이스케이프 + 양옆 % 부착.
     * 키워드가 없으면 null을 반환해, 쿼리에서 키워드 조건이 통째로 무시되게 한다.
     */
    private static String toKeywordPattern(String keyword) {
        if (keyword == null || keyword.isBlank()) return null;
        return "%" + escapeLike(keyword.toLowerCase()) + "%";
    }

    /** LIKE 패턴의 특수문자(\, %, _)를 리터럴로 이스케이프. 쿼리의 ESCAPE 절과 함께 쓴다. */
    private static String escapeLike(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    /** 창고를 조회하고 활성 상태를 검증한다. 없거나 비활성이면 WarehouseNotFoundException. */
    private WarehouseInfo resolveActiveWarehouse(String warehouseCode) {
        return salesInventoryClient.findWarehouseByCode(warehouseCode)
                .filter(WarehouseInfo::active)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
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
        int year = Year.now(clock).getValue();
        String prefix = "SO-" + year + "-";
        return salesOrderRepository.findLatestSoNumberByPrefix(prefix)
                .map(latest -> {
                    int seq = Integer.parseInt(latest.substring(prefix.length())) + 1;
                    return prefix + String.format("%04d", seq);
                })
                .orElse(prefix + "0001");
    }
}
