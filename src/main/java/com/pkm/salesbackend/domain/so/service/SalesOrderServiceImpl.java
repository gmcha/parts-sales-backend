package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.SalesOrderLine;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.domain.so.dto.response.BranchSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.HqSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.OrderItemStockResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderApproveRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderAvailabilityResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderLineRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderListResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderRejectRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderSearchCondition;
import com.pkm.salesbackend.domain.so.mapper.SalesOrderMapper;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.annotation.PostConstruct;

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
@RequiredArgsConstructor
public class SalesOrderServiceImpl implements SalesOrderService {
    // 클래스 레벨 @Transactional(readOnly=true)는 제거됨 — 그게 조회 메서드의 외부 호출까지 트랜잭션으로 감쌌다.
    // 모든 메서드는 외부 통신을 트랜잭션 밖에서 하고, DB 구간만 명시적 read/writeTx로 감싼다(컨벤션: 외부 통신은 tx 밖).
    // DB 접근이 없는 메서드(getCreateForm·getFormItemStock)는 어떤 tx도 열지 않는다.

    private static final int MAX_LINES = 50;

    private final Clock clock;
    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderLineRepository salesOrderLineRepository;
    private final SalesUserGuard userGuard;
    private final SalesItemClient salesItemClient;
    private final SalesInventoryClient salesInventoryClient;
    private final SalesActivityClient salesActivityClient;
    private final IdempotencyService idempotencyService;
    private final SalesOrderMapper salesOrderMapper;
    private final PlatformTransactionManager txManager;

    // 외부 통신(User·Item·Inventory)은 트랜잭션 밖이어야 한다(컨벤션). approve/deliver는 외부 호출 사이에
    // DB 구간이 끼므로, 자기호출로 @Transactional 프록시가 무력화되는 것을 피하려 명시적 TransactionTemplate으로
    // 짧은 트랜잭션을 직접 연다(읽기=readTx, 쓰기=writeTx). @PostConstruct에서 1회 구성.
    private TransactionTemplate readTx;
    private TransactionTemplate writeTx;

    @PostConstruct
    private void initTransactionTemplates() {
        this.writeTx = new TransactionTemplate(txManager);
        this.readTx = new TransactionTemplate(txManager);
        this.readTx.setReadOnly(true);
    }

    // 외부 호출(트랜잭션 밖)과 DB 트랜잭션 사이로 넘기는 값 홀더 — 엔티티가 아닌 평범한 값만 담아
    // detach 이후/세션 밖에서도 안전하게 쓴다(lazy 로딩 누수 방지).
    private record LineSnapshot(String name, int unitPrice, String unit) {}
    private record DraftEditPlan(Map<String, LineSnapshot> existingBySku, Set<String> newSkus) {}
    private record SubmitPlan(Set<String> skus, String fromWarehouseCode) {}
    private record DetailData(SalesOrder order, List<SalesOrderLine> lines, String fromWarehouseCode) {}
    // 입출고 오케스트레이션 값 홀더 — Inventory 커맨드(sku 집계)와 작업 이력 라인(라인별 부품·수량)을 함께 들고 나온다.
    private record DeliverPlan(List<InboundCommand.Item> inboundItems, List<ActivityItemLine> activityLines) {}
    private record ApprovePlan(List<OutboundCommand.Item> outboundItems, List<ActivityItemLine> activityLines) {}
    // 입출고 작업 이력 라인 스냅샷(라인별 1건) — lazy 세션 밖에서도 안전한 평범한 값만 담는다.
    private record ActivityItemLine(String sku, String itemName, int quantity) {}

    private static final int DEFAULT_RANGE_DAYS = 90;
    private static final long MAX_RANGE_DAYS = 365;

    @Override
    public PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable) {
        // DB·매핑만 — 외부 호출 없음. 읽기 tx로 감싸 readOnly 최적화 + 일관 스냅샷.
        return readTx.execute(txStatus ->
                PageResponse.of(salesOrderRepository.findAll(pageable).map(salesOrderMapper::toResponse)));
    }

    @Override
    public PageResponse<SalesOrderListResponse> getSalesOrders(
            SalesOrderSearchCondition condition, Pageable pageable) {

        SalesOrderSearchCondition cond = condition != null
                ? condition
                : new SalesOrderSearchCondition(null, null, null, null, null);

        // 1. 요청자 권한 → 조회 범위 결정 (지점은 자기 창고 강제, 본사는 전체 + 선택적 지점 필터)
        UserInfo user = userGuard.currentUser();
        String forcedWarehouseCode = null;
        String branchCodeFilter = null;
        List<Status> excludedStatuses;
        if (userGuard.isHq(user)) {
            branchCodeFilter = cond.branchCode();            // 본사(ADMIN·HQ_*) — 전체 조회 + 선택적 지점 필터
            excludedStatuses = HQ_HIDDEN_STATUSES;           // 본사는 DRAFT(지점 임시저장)·CANCELED를 볼 수 없음
        } else if (userGuard.isBranch(user)) {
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
        // 페이지 크기 상한 클램프 — 거부 대신 클램프(MCP 도구는 McpPaging로 이미 [1,100], 웹 ?size=는 여기서 상한).
        // 깊은 OFFSET 폭주 방지. Inventory MCP 컨벤션(거부 아닌 clamp)과 정합.
        int clampedSize = Math.min(Math.max(1, pageable.getPageSize()), MAX_PAGE_SIZE);
        Pageable fixedPageable = PageRequest.of(
                pageable.getPageNumber(), clampedSize,
                Sort.by(Sort.Direction.DESC, "updatedAt", "id"));

        // 창고 한정: 지점은 강제 코드, 본사는 선택적 지점 필터. 둘 다 없으면 null(전체).
        String warehouseCode = forcedWarehouseCode != null
                ? forcedWarehouseCode
                : (branchCodeFilter != null && !branchCodeFilter.isBlank() ? branchCodeFilter : null);

        // 선택 조건은 "없으면 null"로 넘겨 쿼리에서 무시되게 한다(빈 리스트도 null로).
        String keywordPattern = toKeywordPattern(cond.keyword());
        List<Status> statusFilter = isEmpty(cond.statuses()) ? null : cond.statuses();
        List<Status> excludedFilter = isEmpty(excludedStatuses) ? null : excludedStatuses;

        // 4. [읽기 tx] 페이징 조회 + 라인 집계 — 외부 호출(findCurrentUser)은 위에서 이미 끝남.
        Page<SalesOrderListResponse> mapped = readTx.execute(txStatus -> {
            Page<SalesOrder> page = salesOrderRepository.search( // 동적쿼리 제거 (JPQL로 대체)
                    keywordPattern, statusFilter, warehouseCode, excludedFilter,
                    startInclusive, endExclusive, fixedPageable);
            // 라인 집계(itemCount·totalQuantity) — 페이지 soNumber들만 1쿼리로
            List<String> soNumbers = page.getContent().stream().map(SalesOrder::getSoNumber).toList();
            Map<String, SalesOrderLineAggregate> aggMap = soNumbers.isEmpty()
                    ? Map.of()
                    : salesOrderLineRepository.aggregateBySoNumbers(soNumbers).stream()
                            .collect(Collectors.toMap(SalesOrderLineAggregate::getSoNumber, a -> a));
            return page.map(o -> {
                SalesOrderLineAggregate agg = aggMap.get(o.getSoNumber());
                long itemCount = agg != null ? agg.getItemCount() : 0L;
                long totalQuantity = agg != null ? agg.getTotalQuantity() : 0L;
                return salesOrderMapper.toListResponse(o, itemCount, totalQuantity);
            });
        });
        return PageResponse.of(mapped);
    }

    @Override
    public SalesOrderFormResponse getCreateForm() {
        // 발주 등록 폼 진입 — 요청자(지점 사용자)의 소속 창고를 서버가 결정해 미리 채운다 (생성과 동일 권한).
        UserInfo user = userGuard.requireBranchUser("발주 요청 등록은 지점 사용자만 가능합니다.");
        WarehouseInfo warehouse = resolveActiveWarehouse(user.tenancyId());

        return new SalesOrderFormResponse(warehouse.code(), warehouse.name());
    }

    @Override
    public OrderItemStockResponse getFormItemStock(String sku, String warehouseCode) {
        // 발주 폼 아이템 선택 — 지점 사용자(BRANCH_*)만, 본인 소속 창고 재고만 조회한다.
        UserInfo user = userGuard.requireBranchUser("발주 아이템 조회는 지점 사용자만 가능합니다.");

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

        return salesOrderMapper.toOrderItemStockResponse(warehouseCode, item, stock);
    }

    @Override
    public SalesOrderDetailResponse getSalesOrderDetail(String soNumber, boolean includeStock) {
        // 상세 조회 — 로그인 사용자면 접근하되, 데이터 범위는 목록(getSalesOrders)과 동일하게 권한별로 제한한다.
        //   본사(ADMIN·HQ_*): 전체 열람 / 지점(BRANCH_*): 자기 소속 창고(tenancyId)의 발주만.
        UserInfo user = userGuard.currentUser();   // 외부 호출, 트랜잭션 밖

        // [읽기 tx] 대상 조회 + 권한/tenancy 범위 제한 + 라인 materialize(lazy를 tx 안에서 초기화해 들고 나온다).
        DetailData data = readTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            if (userGuard.isBranch(user)) {
                // 지점은 타 지점 발주를 soNumber만 바꿔 들여다보지 못하도록 자기 창고로 한정.
                // Tenancy 위반은 403이 아니라 404로 은닉한다(리소스 존재 사실 노출 방지 — 에러표준 §4).
                // 메시지도 일반 not-found와 동일하게 맞춰 "존재하지만 권한 없음"과 "없음"을 구분 불가능하게 한다.
                if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
                    throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
                }
            } else if (!userGuard.isHq(user)) {
                throw new ForbiddenRoleException("발주 요청 상세 조회 권한이 없습니다.");
            }
            // 연관 라인을 tx 안에서 초기화해 detached 리스트로 들고 나온다(open-in-view=false).
            List<SalesOrderLine> lines = new ArrayList<>(order.getLines());
            return new DetailData(order, lines, order.getFromWarehouseCode());
        });

        // [트랜잭션 밖] 라인별 재고(current/safety)는 출고 창고 기준으로 Inventory에서 일괄 조회 — 외부 호출.
        // includeStock=false면 호출하지 않고 빈 맵 → 응답 stock은 null. 라인이 비면 findStocks 계약(not empty) 보호.
        Map<String, StockInfo> stockBySku = Map.of();
        if (includeStock && !data.lines().isEmpty()) {
            Set<String> skus = data.lines().stream().map(SalesOrderLine::getSku).collect(Collectors.toSet());
            Map<String, StockInfo> fetched = salesInventoryClient.findStocks(data.fromWarehouseCode(), skus);
            // 구현체가 부분 맵을 줘도 NPE 없도록 요청한 모든 sku를 0(DEFAULT)으로 정규화.
            Map<String, StockInfo> normalized = new HashMap<>();
            for (String sku : skus) {
                normalized.put(sku, fetched.getOrDefault(sku, StockInfo.empty(sku)));
            }
            stockBySku = normalized;
        }

        return salesOrderMapper.toDetailResponse(data.order(), data.lines(), stockBySku);
    }

    @Override
    public SalesOrderAvailabilityResponse checkAvailability(String soNumber, String warehouseCode) {
        // 발주 승인 결정 지원용 점검 — 본사 의사결정자(ADMIN·HQ_MANAGER)만. (승인과 동일 권한)
        UserInfo user = userGuard.currentUser();   // 외부 호출, 트랜잭션 밖
        userGuard.requireDecision(user, "발주 가용성 점검은 ADMIN 또는 HQ_MANAGER만 가능합니다.");

        // [읽기 tx] 대상 조회 + 라인 sku별 요청 수량 집계(lazy 라인을 tx 안에서 읽어 평범한 맵으로 들고 나온다).
        //   라인 순서 보존(LinkedHashMap), 중복 sku는 방어적으로 합산. 존재 검증을 창고 검증보다 먼저 둔다(원래 순서 유지).
        Map<String, Integer> requestedBySku = readTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            Map<String, Integer> agg = new LinkedHashMap<>();
            order.getLines().stream()
                    .sorted(Comparator.comparing(SalesOrderLine::getLineNo))
                    .forEach(line -> agg.merge(line.getSku(), line.getQuantity(), Integer::sum));
            return agg;
        });

        // 점검 대상 창고 존재·활성 검증 — 외부 호출(트랜잭션 밖). 없거나 비활성이면 422(SO_WAREHOUSE_NOT_FOUND). 승인 플로우와 동일.
        WarehouseInfo warehouse = resolveActiveWarehouse(warehouseCode);

        // 재고 일괄 조회 — 외부 호출. 라인이 없으면 findStocks 계약(skus not empty) 위반이므로 호출하지 않는다.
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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse createSalesOrder(SalesOrderCreateRequest request) {
        // 1. 요청자 정보 조회 — 외부 호출, 트랜잭션 밖. DRAFT는 BRANCH_STAFF·BRANCH_MANAGER만 가능.
        UserInfo user = userGuard.requireBranchUser("임시저장은 지점 사용자만 가능합니다.");

        List<SalesOrderLineRequest> lines = request.lines() != null ? request.lines() : List.of();

        // 2. 출고 창고는 요청자 소속에서 도출 — tenancyId(=창고코드). 프론트가 임의 창고를 보낼 수 없게 서버가 결정.
        //    소속 창고가 없으면(null/blank) 외부(Inventory)로 null이 새지 않게 4xx로 차단.
        String fromWarehouseCode = userGuard.requireBranchWarehouse(
                user, "소속 지점(창고)이 없는 사용자는 발주를 등록할 수 없습니다.");

        // 3. 외부 조회 — 창고/부품 스냅샷 확보(모두 트랜잭션 밖). 이력이라 생성 시점에 백엔드가 직접 조회한 값으로 기록.
        WarehouseInfo warehouse = resolveActiveWarehouse(fromWarehouseCode);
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

        // 4. totalAmount 계산 (백엔드가 조회한 단가 기준)
        long totalAmount = 0L;
        for (SalesOrderLineRequest lineReq : lines) {
            totalAmount += (long) itemMap.get(lineReq.sku()).unitPrice() * lineReq.quantity();
        }

        // 5. [쓰기 tx] 채번 + 발주 저장 — DB 구간만 트랜잭션. (외부 호출은 위에서 이미 끝남)
        Map<String, ItemInfo> resolvedItems = itemMap;
        long finalTotal = totalAmount;
        SalesOrderResponse created = writeTx.execute(txStatus -> {
            String soNumber = generateSoNumber();
            SalesOrder order = salesOrderMapper.toSalesOrder(
                    soNumber, fromWarehouseCode, warehouse.name(),
                    finalTotal, request.note(), user, OffsetDateTime.now(clock));
            // 라인 추가 (sku·quantity + 부품 스냅샷) — cascade=ALL이라 save에서 라인도 함께 INSERT된다.
            for (int i = 0; i < lines.size(); i++) {
                SalesOrderLineRequest lineReq = lines.get(i);
                ItemInfo item = resolvedItems.get(lineReq.sku());
                order.addLine(salesOrderMapper.toSalesOrderLine((long) (i + 1), lineReq, item));
            }
            salesOrderRepository.save(order);
            return salesOrderMapper.toResponse(order);
        });

        // 6. 작업 이력 기록 — 커밋 후 트랜잭션 밖, best-effort(실패해도 생성 결과를 깨지 않음).
        salesActivityClient.record(SalesActivityAction.SO_CREATE, created.soNumber());
        return created;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse updateDraft(String soNumber, SalesOrderCreateRequest request) {
        // 1. 요청자 — 외부 호출, 트랜잭션 밖. 생성과 동일하게 지점 사용자(BRANCH_*)만.
        UserInfo user = userGuard.requireBranchUser("임시저장 수정은 지점 사용자만 가능합니다.");

        List<SalesOrderLineRequest> reqLines = request.lines() != null ? request.lines() : List.of();

        // 2. [읽기 tx] 대상 DRAFT 조회 + 소속/상태 검증 + 기존 라인 스냅샷 확보 + 신규 sku 도출.
        //    Tenancy 위반은 404로 은닉(에러표준 §4) — 상태(422)·권한(403)보다 먼저 검사해 타 지점 발주 존재·상태 노출 차단.
        //    lazy 라인을 tx 안에서 읽어 스냅샷(name/price/unit)을 평범한 값(LineSnapshot)으로 들고 나온다.
        DraftEditPlan plan = readTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
                throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
            }
            if (order.getStatus() != Status.DRAFT) {
                throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 수정할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
            }
            Map<String, LineSnapshot> existingBySku = new HashMap<>();
            for (SalesOrderLine l : order.getLines()) {
                existingBySku.putIfAbsent(l.getSku(),
                        new LineSnapshot(l.getNameSnapshot(), l.getUnitPriceSnapshot(), l.getUnitSnapshot()));
            }
            Set<String> newSkus = reqLines.stream()
                    .map(SalesOrderLineRequest::sku)
                    .filter(sku -> !existingBySku.containsKey(sku))
                    .collect(Collectors.toSet());
            return new DraftEditPlan(existingBySku, newSkus);
        });

        // 3. [트랜잭션 밖] 신규 sku만 부품 조회 — 새로 들어온 라인만 존재·활성 검증 + 스냅샷 확보.
        Map<String, ItemInfo> itemMap = Map.of();
        if (!plan.newSkus().isEmpty()) {
            itemMap = salesItemClient.findBySkus(plan.newSkus());
            for (String sku : plan.newSkus()) {
                if (!itemMap.containsKey(sku)) throw new ItemNotFoundException(sku);
                if (!itemMap.get(sku).active()) throw new InvalidSalesOrderException("비활성 부품은 주문할 수 없습니다: sku=" + sku);
            }
        }

        // 4. [쓰기 tx] 라인 재구성 + 헤더 갱신 — DB 구간만 트랜잭션.
        Map<String, ItemInfo> newItems = itemMap;
        SalesOrderResponse updated = writeTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            // 재진입 방어 — 읽기 tx 이후 상태가 바뀌었을 수 있어 DRAFT 재확인.
            if (order.getStatus() != Status.DRAFT) {
                throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 수정할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
            }
            // 라인 재구성 — 기존 sku는 기존 스냅샷 재사용(가격/명/단위), 신규 sku는 조회한 스냅샷 사용.
            // totalAmount는 전 라인의 스냅샷 단가 × 수량으로 정확히 재계산한다.
            List<SalesOrderLine> newLines = new ArrayList<>();
            long totalAmount = 0L;
            for (int i = 0; i < reqLines.size(); i++) {
                SalesOrderLineRequest lineReq = reqLines.get(i);
                LineSnapshot prev = plan.existingBySku().get(lineReq.sku());
                String nameSnapshot;
                int unitPriceSnapshot;
                String unitSnapshot;
                if (prev != null) {
                    nameSnapshot = prev.name();
                    unitPriceSnapshot = prev.unitPrice();
                    unitSnapshot = prev.unit();
                } else {
                    ItemInfo item = newItems.get(lineReq.sku());
                    nameSnapshot = item.name();
                    unitPriceSnapshot = item.unitPrice();
                    unitSnapshot = item.unit();
                }
                newLines.add(salesOrderMapper.toSalesOrderLine(
                        (long) (i + 1), lineReq.sku(), lineReq.quantity(),
                        nameSnapshot, unitPriceSnapshot, unitSnapshot));
                totalAmount += (long) unitPriceSnapshot * lineReq.quantity();
            }

            // 기존 라인 전체 교체 — (sales_order_id, line_no) UNIQUE 제약 때문에 한 flush에서 INSERT가 DELETE보다
            // 먼저 실행되면 line_no가 겹쳐 충돌한다. 기존 라인을 비우고 먼저 flush해 DELETE를 반영한 뒤 신규 라인 추가.
            order.clearLines();
            salesOrderRepository.flush();
            newLines.forEach(order::addLine);

            // 헤더 갱신(note·totalAmount·draft 행위자) + 라인만 바뀌어도 updatedAt이 갱신되도록 명시적 touch.
            OffsetDateTime now = OffsetDateTime.now(clock);
            order.updateDraft(request.note(), totalAmount, user.employeeNumber(), user.name(), now);
            order.touch(now);

            return salesOrderMapper.toResponse(order);
        });

        // 작업 이력 기록 — 커밋 후 트랜잭션 밖, best-effort.
        salesActivityClient.record(SalesActivityAction.SO_UPDATE, soNumber);
        return updated;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse submitSalesOrder(String soNumber) {
        // 1. 요청자 확인 — 외부 호출, 트랜잭션 밖.
        UserInfo user = userGuard.currentUser();

        // 2. [읽기 tx] 대상 조회 + tenancy/권한/상태 검증 + 라인 검증 + 조회 대상(sku·창고코드) 확정.
        //    Tenancy 위반은 404로 은닉(에러표준 §4) — 권한(403)·상태(422)보다 먼저 검사한다.
        SubmitPlan plan = readTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            if (userGuard.isBranch(user)
                    && !order.getFromWarehouseCode().equals(user.tenancyId())) {
                throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
            }
            userGuard.requireRole(user, "BRANCH_MANAGER", "발주 요청 제출은 BRANCH_MANAGER만 가능합니다.");
            if (order.getStatus() != Status.DRAFT) {
                throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 제출할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
            }
            List<SalesOrderLine> lines = order.getLines();
            validateRequestedLines(lines);   // 1개 이상, 50개 이하, SKU 중복 없음
            Set<String> skus = lines.stream().map(SalesOrderLine::getSku).collect(Collectors.toSet());
            return new SubmitPlan(skus, order.getFromWarehouseCode());
        });

        // 3. [트랜잭션 밖] 부품 실시간 조회(활성 확인) + 창고 검증 — 외부 호출.
        Map<String, ItemInfo> itemMap = salesItemClient.findBySkus(plan.skus());
        for (String sku : plan.skus()) {
            if (!itemMap.containsKey(sku)) throw new ItemNotFoundException(sku);
            if (!itemMap.get(sku).active()) throw new InvalidSalesOrderException("비활성 부품은 주문할 수 없습니다: sku=" + sku);
        }
        WarehouseInfo warehouse = resolveActiveWarehouse(plan.fromWarehouseCode());

        // 4. [쓰기 tx] 스냅샷 반영 + totalAmount 계산 + 상태 전환 — DB 구간만 트랜잭션.
        SalesOrderResponse submitted = writeTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            // 재진입 방어 — 읽기 tx 이후 상태가 바뀌었을 수 있어 DRAFT 재확인.
            if (order.getStatus() != Status.DRAFT) {
                throw new InvalidSalesOrderException("DRAFT 상태인 발주 요청만 제출할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
            }
            List<SalesOrderLine> lines = order.getLines();
            lines.forEach(line -> {
                ItemInfo item = itemMap.get(line.getSku());
                if (item == null) throw new ItemNotFoundException(line.getSku());   // 읽기 이후 라인 변동 방어
                line.applySnapshot(item.name(), item.unitPrice(), item.unit());
            });
            long totalAmount = lines.stream()
                    .mapToLong(l -> (long) itemMap.get(l.getSku()).unitPrice() * l.getQuantity())
                    .sum();
            order.applySubmitSnapshot(warehouse.name(), totalAmount);
            order.submit(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));
            return salesOrderMapper.toResponse(order);
        });

        // 작업 이력 기록(draft 제출) — 커밋 후 트랜잭션 밖, best-effort.
        salesActivityClient.record(SalesActivityAction.SO_SUBMIT, soNumber);
        return submitted;
    }

    // 멱등 저장 키 — 선행 문서 soNumber를 그대로 멱등키로 쓰되(규약 §2.3(a)·§4.1), 같은 soNumber라도
    // approve/deliver는 별개 사건이라 작업별로 스코프한다(규약 §4.1: 서버가 (호출 종류, 키) 단위로 판정).
    private static String approveIdempotencyKey(String soNumber) {
        return "so-approve:" + soNumber;
    }

    private static String deliverIdempotencyKey(String soNumber) {
        return "so-deliver:" + soNumber;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse approveSalesOrder(String soNumber, SalesOrderApproveRequest request) {
        // 0. 요청자 신원은 토큰에서 결정(컨벤션 §9·§12). 멱등성(§11) — 위험 명령(출고).
        //    멱등키는 선행 문서 soNumber를 서버가 그대로 쓴다(규약 §2.3(a)·§4.1) — 프론트가 UUID를 만들지 않는다.
        //    완료 재요청=원응답 replay, in-flight=409, payload 불일치=422.
        //    fingerprint를 사번(preferred_username)에 묶어 다른 사용자가 같은 키로 남의 응답을 replay하지 못하게 한다.
        //    ★ 외부 통신(User 조회·Inventory 출고)을 포함하므로 오케스트레이션은 트랜잭션 밖에서 돈다
        //      (NOT_SUPPORTED — 클래스 readOnly 무력화). DB는 doApprove 안의 짧은 트랜잭션 2개로만 만진다.
        String idempotencyKey = approveIdempotencyKey(soNumber);
        UserInfo user = userGuard.currentUser();          // 외부 호출 — 트랜잭션 밖
        String fp = idempotencyService.fingerprint(
                user.employeeNumber(), "PATCH", "/api/sales-orders/" + soNumber + "/approve", request);
        Optional<SalesOrderResponse> replay =
                idempotencyService.beginOrReplay(idempotencyKey, fp, SalesOrderResponse.class);
        if (replay.isPresent()) {
            return replay.get();
        }
        try {
            // 작업 이력(SO_APPROVE → HQ_ISSUE 순)은 doApprove 안에서 SHIPPED 커밋 직후 기록한다.
            // 멱등 replay(위 early-return)는 doApprove를 타지 않아 실승인 1회만 기록된다. best-effort.
            return doApprove(user, soNumber, request, idempotencyKey);
        } catch (RuntimeException e) {
            idempotencyService.abort(idempotencyKey);   // 실패 → IN_PROGRESS 제거(재시도 깨끗)
            throw e;
        }
    }

    private SalesOrderResponse doApprove(UserInfo user, String soNumber,
                                         SalesOrderApproveRequest request, String idempotencyKey) {
        // 1. 요청자 — 본사 ADMIN·HQ_MANAGER만 승인 가능. (HQ_STAFF·지점 불가)
        userGuard.requireDecision(user, "발주 요청 승인은 ADMIN 또는 HQ_MANAGER만 가능합니다.");

        // 2. [트랜잭션 #1 · 읽기] 대상 조회 + 상태 검증(REQUESTED) + 출고 품목 집계 + 라인 스냅샷.
        //    lazy 라인(open-in-view=false)은 세션 안에서만 읽히므로, 외부 호출에 넘길 값(OutboundCommand.Item)을
        //    여기서 확정해 들고 나온다. 작업 이력은 라인 단위 1건씩 남길 수 있게 라인 스냅샷도 함께 떠낸다.
        ApprovePlan plan = readTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            if (order.getStatus() != Status.REQUESTED) {
                throw new InvalidSalesOrderException(
                        "REQUESTED 상태인 발주 요청만 승인할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
            }
            List<SalesOrderLine> lines = order.getLines();
            if (lines.isEmpty()) {
                throw new InvalidSalesOrderException("승인할 발주 요청에 품목이 없습니다: soNumber=" + soNumber);
            }
            Map<String, Integer> requiredBySku = new HashMap<>();
            List<ActivityItemLine> activityLines = new ArrayList<>();
            for (SalesOrderLine line : lines) {
                requiredBySku.merge(line.getSku(), line.getQuantity(), Integer::sum);
                // 작업 이력은 라인별로 1건 — 부품 스냅샷(sku·명)과 출고 수량을 lazy 세션 안에서 평범한 값으로 떠낸다.
                activityLines.add(new ActivityItemLine(line.getSku(), line.getNameSnapshot(), line.getQuantity()));
            }
            List<OutboundCommand.Item> outboundItems = requiredBySku.entrySet().stream()
                    .map(e -> new OutboundCommand.Item(e.getKey(), e.getValue()))
                    .toList();
            return new ApprovePlan(outboundItems, activityLines);
        });

        // 3. [트랜잭션 밖 · 외부 통신] 출고 창고 검증(읽기) + Inventory 출고 차감(쓰기).
        //    컨벤션: 외부 통신은 트랜잭션 밖 — 외부 I/O 동안 DB 커넥션을 잡지 않는다.
        //    재고 충분성은 Inventory가 단일 진실원본으로 검증한다(미취급 → 404, 가용 부족 → 422 로 클라이언트가 변환).
        WarehouseInfo toWarehouse = resolveActiveWarehouse(request.toWarehouseCode());
        salesInventoryClient.requestOutbound(new OutboundCommand(toWarehouse.code(), soNumber, plan.outboundItems()));

        // 4. [트랜잭션 #2 · 쓰기] 출고 성공 → SHIPPED 전이 + 스냅샷 + 멱등 COMPLETED(상태 전이와 원자적 커밋).
        //    ⚠️ dual-write: 외부 출고가 끝난 뒤 이 트랜잭션이 실패하면 "Inventory는 차감됐는데 주문은 REQUESTED" 불일치 가능.
        //       (외부 호출을 트랜잭션 밖으로 뺐어도 saga 특성상 잔존 — 실연동 시 보상/Outbox/정합성 배치로 보강 필요.)
        //       다만 이 트랜잭션은 외부 I/O를 포함하지 않아 짧고, 커넥션 점유·충돌 창이 최소화된다.
        SalesOrderResponse shipped = writeTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            order.approve(toWarehouse.code(), toWarehouse.name(),
                    user.employeeNumber(), user.name(), OffsetDateTime.now(clock));
            SalesOrderResponse response = salesOrderMapper.toResponse(order);
            idempotencyService.complete(idempotencyKey, 200, response);
            return response;
        });

        // 5. 작업 이력 기록 — 커밋 후 트랜잭션 밖, best-effort. 멱등 replay는 approveSalesOrder의 early-return으로
        //    여기 도달하지 않아 실승인 1회당 1세트만 기록된다. 실제 업무 순서(승인 → 본사 창고 출고)대로 기록한다:
        //    (1) SO_APPROVE — 문서 승인 이벤트(수량 없음) 1건.
        salesActivityClient.record(SalesActivityAction.SO_APPROVE, soNumber);
        //    (2) HQ_ISSUE — 물리 출고 이력. 라인 N개면 N번 호출(설계서: 출고는 부품·수량 동반).
        //        itemId는 Sales 라인에 보관하지 않아 null(설계서상 N) — itemSku·itemName 스냅샷만 검색용으로 넘긴다.
        for (ActivityItemLine line : plan.activityLines()) {
            salesActivityClient.recordItemMovement(
                    SalesActivityAction.HQ_ISSUE, soNumber,
                    line.quantity(), null, line.sku(), line.itemName());
        }
        return shipped;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse deliverSalesOrder(String soNumber) {
        // 0. 요청자 신원은 토큰에서 결정(컨벤션 §9·§12). 멱등성(§11) — 위험 명령(입고).
        //    멱등키는 선행 문서 soNumber를 서버가 그대로 쓴다(규약 §2.3(a)·§4.1) — 프론트가 UUID를 만들지 않는다.
        //    body 없는 명령이라 fingerprint는 caller(사번)+method+path. 사번을 묶어 cross-principal replay를 차단한다.
        //    ★ approve와 동일하게 외부 통신(User 조회·Inventory 입고)을 포함하므로 트랜잭션 밖에서 오케스트레이션한다.
        String idempotencyKey = deliverIdempotencyKey(soNumber);
        UserInfo user = userGuard.currentUser();          // 외부 호출 — 트랜잭션 밖
        String fp = idempotencyService.fingerprint(
                user.employeeNumber(), "PATCH", "/api/sales-orders/" + soNumber + "/deliver", null);
        Optional<SalesOrderResponse> replay =
                idempotencyService.beginOrReplay(idempotencyKey, fp, SalesOrderResponse.class);
        if (replay.isPresent()) {
            return replay.get();
        }
        try {
            return doDeliver(user, soNumber, idempotencyKey);
        } catch (RuntimeException e) {
            idempotencyService.abort(idempotencyKey);
            throw e;
        }
    }

    private SalesOrderResponse doDeliver(UserInfo user, String soNumber, String idempotencyKey) {
        // 1. 요청자 — 지점 사용자(BRANCH_*)만 입고 등록 가능.
        userGuard.requireBranch(user, "입고 등록은 지점 사용자만 가능합니다.");

        // 2. [트랜잭션 #1 · 읽기] 대상 조회 + tenancy 검증(본인 소속 창고 발주만) + 입고 품목 집계 + 라인 스냅샷.
        //    tenancy 위반은 404로 은닉(에러표준 §4). 검증 통과 시 order.fromWarehouseCode == user.tenancyId().
        //    Inventory 커맨드는 sku로 집계하고, 작업 이력은 라인 단위 1건씩 남길 수 있게 라인 스냅샷도 함께 들고 나온다.
        DeliverPlan plan = readTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
                throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
            }
            Map<String, Integer> inboundBySku = new HashMap<>();
            List<ActivityItemLine> activityLines = new ArrayList<>();
            for (SalesOrderLine line : order.getLines()) {
                inboundBySku.merge(line.getSku(), line.getQuantity(), Integer::sum);
                // 작업 이력은 라인별로 1건 — 부품 스냅샷(sku·명)과 주문 수량을 lazy 세션 안에서 평범한 값으로 떠낸다.
                activityLines.add(new ActivityItemLine(line.getSku(), line.getNameSnapshot(), line.getQuantity()));
            }
            List<InboundCommand.Item> inboundItems = inboundBySku.entrySet().stream()
                    .map(e -> new InboundCommand.Item(e.getKey(), e.getValue()))
                    .toList();
            return new DeliverPlan(inboundItems, activityLines);
        });

        // 3. [트랜잭션 밖 · 외부 쓰기] Inventory 지점 입고 처리(수령 지점 창고 재고 +).
        //    수령 창고 = fromWarehouseCode = user.tenancyId()(2의 검증으로 동치). 외부 I/O 동안 트랜잭션을 열지 않는다.
        salesInventoryClient.requestInbound(new InboundCommand(user.tenancyId(), soNumber, plan.inboundItems()));

        // 4. [트랜잭션 #2 · 쓰기] 입고 성공 → SHIPPED → DELIVERED 전이 + 멱등 COMPLETED(상태 전이와 원자적 커밋).
        //    ⚠️ dual-write: approve와 동일하게 외부 입고 후 이 트랜잭션 실패 시 불일치 가능(보상/Outbox/정합성 배치로 보강 대상).
        SalesOrderResponse delivered = writeTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            order.deliver(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));
            SalesOrderResponse response = salesOrderMapper.toResponse(order);
            idempotencyService.complete(idempotencyKey, 200, response);
            return response;
        });

        // 5. 작업 이력 기록(입고 처리) — 커밋 후 트랜잭션 밖, best-effort. 라인 N개면 N번 호출(설계서: 입고는 부품·수량 동반).
        //    itemId는 Sales 라인에 보관하지 않아 null(설계서상 N) — itemSku·itemName 스냅샷만 검색용으로 넘긴다.
        //    멱등 replay는 deliverSalesOrder의 early-return으로 여기 도달하지 않아, 실입고 1회당 1세트만 기록된다.
        for (ActivityItemLine line : plan.activityLines()) {
            salesActivityClient.recordItemMovement(
                    SalesActivityAction.GR_RECEIVE, soNumber,
                    line.quantity(), null, line.sku(), line.itemName());
        }
        return delivered;
    }

    @Override
    public HqSalesOrderKpiResponse getHqKpis(String warehouseCodeParam) {
        // 본사(ADMIN·HQ_*)만 조회 가능.
        UserInfo user = userGuard.currentUser();   // 외부 호출, 트랜잭션 밖
        if (!userGuard.isHq(user)) {
            throw new ForbiddenRoleException("본사 권한이 필요합니다.");
        }
        // 조회 스코프 해소 — 없음/공백·ALL이면 전 지점 전역(null), 특정 코드면 존재·활성 검증 후 그 창고로 한정.
        String warehouseCode = resolveHqKpiWarehouseCode(warehouseCodeParam);   // 외부 호출(Inventory) 가능, 트랜잭션 밖

        // 최근 7일 판매 거절 집계 기준: 현재시각 − 7일 (rejectedAt >= cutoff). 롤링 윈도.
        OffsetDateTime rejectedSince = OffsetDateTime.now(clock).minusDays(7);

        // [읽기 tx] 집계 카운트만 — 외부 호출 없음.
        boolean allWarehouses = warehouseCode == null;
        return readTx.execute(txStatus -> {
            long totalActiveCount = allWarehouses
                    ? salesOrderRepository.countByStatusNotIn(KPI_INACTIVE_STATUSES)
                    : salesOrderRepository.countByFromWarehouseCodeAndStatusNotIn(warehouseCode, KPI_INACTIVE_STATUSES);
            long pendingApprovalCount = allWarehouses
                    ? salesOrderRepository.countByStatus(Status.REQUESTED)
                    : salesOrderRepository.countByFromWarehouseCodeAndStatus(warehouseCode, Status.REQUESTED);
            long recentRejectedCount = allWarehouses
                    ? salesOrderRepository.countByStatusAndRejectedAtGreaterThanEqual(Status.REJECTED, rejectedSince)
                    : salesOrderRepository.countByFromWarehouseCodeAndStatusAndRejectedAtGreaterThanEqual(
                            warehouseCode, Status.REJECTED, rejectedSince);
            return new HqSalesOrderKpiResponse(totalActiveCount, pendingApprovalCount, recentRejectedCount);
        });
    }

    /**
     * 본사 발주 KPI의 집계 대상 창고 코드를 해소한다(본사 역할 검증은 호출 측에서 이미 끝남).
     * <ul>
     *   <li>없음/공백 또는 'ALL'(대소문자 무시) — 전 지점 전역 집계를 뜻하며 {@code null}을 반환한다.</li>
     *   <li>특정 코드 — 오타·존재하지 않는 코드가 0건으로 조용히 반환되지 않게 존재·활성 창고인지 검증한다(없거나 비활성이면 422).</li>
     * </ul>
     * 외부 호출(Inventory)을 동반하므로 호출 측이 트랜잭션 밖에서 호출한다.
     *
     * @return 집계 대상 창고 코드. 전체(ALL)·미지정 모드면 {@code null}(전 지점 합산).
     */
    private String resolveHqKpiWarehouseCode(String warehouseCodeParam) {
        if (warehouseCodeParam == null || warehouseCodeParam.isBlank()
                || ALL_WAREHOUSES_CODE.equalsIgnoreCase(warehouseCodeParam.trim())) {
            return null;
        }
        return resolveActiveWarehouse(warehouseCodeParam.trim()).code();
    }

    @Override
    public BranchSalesOrderKpiResponse getBranchKpis(String warehouseCodeParam) {
        // 지점(BRANCH_*)·ADMIN만 조회 가능. 조회 대상 지점(창고)을 역할에 따라 해소한다.
        UserInfo user = userGuard.currentUser();   // 외부 호출, 트랜잭션 밖
        String warehouseCode = resolveBranchKpiWarehouseCode(user, warehouseCodeParam);

        // 최근 7일 입고 집계 기준: 현재시각 − 7일 (receivedAt >= cutoff). 롤링 윈도.
        OffsetDateTime receivedSince = OffsetDateTime.now(clock).minusDays(7);

        // [읽기 tx] 집계 카운트만 — 외부 호출 없음.
        return readTx.execute(txStatus -> {
            // warehouseCode == null → ADMIN '전체' 모드: 창고 한정 없이 전 지점 합산.
            if (warehouseCode == null) {
                long totalActiveCount = salesOrderRepository.countByStatusNotIn(BRANCH_KPI_INACTIVE_STATUSES);
                long pendingBranchApprovalCount = salesOrderRepository.countByStatus(Status.DRAFT);
                long pendingHqApprovalCount = salesOrderRepository.countByStatus(Status.REQUESTED);
                long pendingArrivalCount = salesOrderRepository.countByStatus(Status.SHIPPED);
                long recentReceivedCount = salesOrderRepository
                        .countByStatusAndReceivedAtGreaterThanEqual(Status.DELIVERED, receivedSince);
                return new BranchSalesOrderKpiResponse(
                        totalActiveCount, pendingBranchApprovalCount, pendingHqApprovalCount,
                        pendingArrivalCount, recentReceivedCount);
            }
            long totalActiveCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatusNotIn(warehouseCode, BRANCH_KPI_INACTIVE_STATUSES);
            long pendingBranchApprovalCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatus(warehouseCode, Status.DRAFT);
            long pendingHqApprovalCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatus(warehouseCode, Status.REQUESTED);
            long pendingArrivalCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatus(warehouseCode, Status.SHIPPED);
            long recentReceivedCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatusAndReceivedAtGreaterThanEqual(
                            warehouseCode, Status.DELIVERED, receivedSince);
            return new BranchSalesOrderKpiResponse(
                    totalActiveCount, pendingBranchApprovalCount, pendingHqApprovalCount,
                    pendingArrivalCount, recentReceivedCount);
        });
    }

    /**
     * 지점 발주 KPI의 집계 대상 지점(창고) 코드를 역할에 따라 해소한다.
     * <ul>
     *   <li>BRANCH_* — 본인 소속 창고(tenancyId)로 한정. warehouseCode 파라미터는 무시(타 지점 열람 차단).</li>
     *   <li>ADMIN — 조회할 지점을 warehouseCode로 명시해야 한다(없으면 400). 'ALL'(대소문자 무시)이면 전 지점 합산을 뜻하며 {@code null}을 반환한다. 그 외에는 존재·활성 창고인지 검증한다(없거나 비활성이면 422).</li>
     *   <li>그 외(HQ_MANAGER·HQ_STAFF 등) — 403.</li>
     * </ul>
     * 외부 호출(User·Inventory)을 동반하므로 호출 측이 트랜잭션 밖에서 호출한다.
     *
     * @return 집계 대상 창고 코드. ADMIN '전체'(ALL) 모드면 {@code null}(전 지점 합산).
     */
    private String resolveBranchKpiWarehouseCode(UserInfo user, String warehouseCodeParam) {
        if (userGuard.isBranch(user)) {
            // 소속 창고가 없으면(tenancyId null/blank) 빈 결과(0건)로 위장되지 않게 4xx로 차단.
            return userGuard.requireBranchWarehouse(
                    user, "소속 지점(창고)이 없는 사용자는 지점 발주 KPI를 조회할 수 없습니다.");
        }
        if ("ADMIN".equals(user.role())) {
            if (warehouseCodeParam == null || warehouseCodeParam.isBlank()) {
                throw new InvalidRequestException(
                        "warehouseCode: ADMIN은 조회할 지점(창고) 코드를 지정해야 합니다.");
            }
            String trimmed = warehouseCodeParam.trim();
            // ADMIN 전용 — 'ALL'이면 특정 지점 검증 없이 전 지점 합산 모드(null 반환).
            if (ALL_WAREHOUSES_CODE.equalsIgnoreCase(trimmed)) {
                return null;
            }
            // 오타·존재하지 않는 코드가 0건으로 조용히 반환되지 않게, 발주 경로와 동일하게 존재·활성 검증.
            return resolveActiveWarehouse(trimmed).code();
        }
        throw new ForbiddenRoleException(
                "지점 발주 KPI 조회는 지점 사용자 또는 ADMIN만 가능합니다.");
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void deleteDraft(String soNumber) {
        // 1. 요청자 — 외부 호출, 트랜잭션 밖. 지점 사용자(BRANCH_*)만 삭제 가능.
        UserInfo user = userGuard.requireBranchUser("발주 요청 삭제는 지점 사용자만 가능합니다.");

        // 2. [쓰기 tx] 대상 조회 + tenancy/상태 검증 + 삭제 — DB 구간만 트랜잭션.
        writeTx.executeWithoutResult(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            // 본인 소속 창고의 발주만 — 타 지점 발주 삭제 차단. Tenancy 위반은 404로 은닉(에러표준 §4).
            if (!order.getFromWarehouseCode().equals(user.tenancyId())) {
                throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
            }
            // DRAFT만 삭제 가능 — 제출 이후 단계는 이력이므로 삭제 금지.
            if (order.getStatus() != Status.DRAFT) {
                throw new InvalidSalesOrderException(
                        "DRAFT 상태인 발주 요청만 삭제할 수 있습니다: soNumber=" + soNumber + ", 현재 상태=" + order.getStatus());
            }
            // cascade=ALL + orphanRemoval로 연관 SalesOrderLine도 함께 삭제된다.
            salesOrderRepository.delete(order);
        });
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse cancelSalesOrder(String soNumber) {
        // 1. 요청자 조회 — 외부 호출, 트랜잭션 밖.
        UserInfo user = userGuard.currentUser();

        // 2. [쓰기 tx] 대상 조회 + tenancy/권한 검증 + 상태 전이 — DB 구간만 트랜잭션.
        SalesOrderResponse canceled = writeTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            // Tenancy 위반은 404로 은닉(에러표준 §4) — 권한(403)보다 먼저 검사해 타 지점 발주 존재를 노출하지 않는다.
            if (userGuard.isBranch(user)
                    && !order.getFromWarehouseCode().equals(user.tenancyId())) {
                throw new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber);
            }
            // 취소 권한 — BRANCH_MANAGER만 가능. (자기 지점 발주에 한해 403이 노출된다)
            userGuard.requireRole(user, "BRANCH_MANAGER", "발주 요청 취소는 BRANCH_MANAGER만 가능합니다.");
            // REQUESTED → CANCELED 전이 + canceled* 스냅샷. (상태 검증은 엔티티가 수행)
            order.cancel(user.employeeNumber(), user.name(), OffsetDateTime.now(clock));
            return salesOrderMapper.toResponse(order);
        });

        // 작업 이력 기록(draft 취소) — 커밋 후 트랜잭션 밖, best-effort.
        salesActivityClient.record(SalesActivityAction.SO_CANCEL, soNumber);
        return canceled;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SalesOrderResponse rejectSalesOrder(String soNumber, SalesOrderRejectRequest request) {
        // 1. 요청자 — 외부 호출, 트랜잭션 밖. 본사 ADMIN·HQ_MANAGER만 거절 가능(승인과 동일 권한).
        UserInfo user = userGuard.currentUser();
        userGuard.requireDecision(user, "발주 요청 거절은 ADMIN 또는 HQ_MANAGER만 가능합니다.");

        // 2. [쓰기 tx] 대상 조회 + 상태 전이 — DB 구간만 트랜잭션.
        SalesOrderResponse rejected = writeTx.execute(txStatus -> {
            SalesOrder order = salesOrderRepository.findBySoNumber(soNumber)
                    .orElseThrow(() -> new SalesOrderNotFoundException("발주 요청을 찾을 수 없습니다: soNumber=" + soNumber));
            // REQUESTED → REJECTED 전이 + rejected*·거절 사유(rejectCause·rejectNote) 기록. (상태 검증은 엔티티가 수행)
            order.reject(user.employeeNumber(), user.name(),
                    request.rejectCause(), request.rejectNote(), OffsetDateTime.now(clock));
            return salesOrderMapper.toResponse(order);
        });

        // 작업 이력 기록 — 커밋 후 트랜잭션 밖, best-effort.
        salesActivityClient.record(SalesActivityAction.SO_REJECT, soNumber);
        return rejected;
    }

    // ── 집계 제외 상태·페이지 크기 상한 ─────────────────
    // 역할 상수·검증과 현재 사용자 해소는 SalesUserGuard로 일원화됨(null-safe).
    // 본사 KPI 활성 발주 집계에서 제외할 상태.
    private static final List<Status> KPI_INACTIVE_STATUSES = List.of(Status.DRAFT, Status.CANCELED, Status.REJECTED);
    // 지점 KPI 전체 발주 집계에서 제외할 상태 (본사와 달리 DRAFT는 포함).
    private static final List<Status> BRANCH_KPI_INACTIVE_STATUSES = List.of(Status.CANCELED, Status.REJECTED);

    /** KPI를 전 지점 합산으로 조회하려고 보내는 warehouseCode 센티넬(대소문자 무시) — 지점·본사 KPI 공용. */
    private static final String ALL_WAREHOUSES_CODE = "ALL";
    private static final List<Status> HQ_HIDDEN_STATUSES = List.of(Status.DRAFT, Status.CANCELED);
    private static final int MAX_PAGE_SIZE = 100;   // 목록 페이지 크기 상한(웹 ?size=·MCP 공통 클램프). McpPaging.MAX_LIMIT과 동일.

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
    // DB 시퀀스(nextval)로 채번한다. nextval은 원자적이라 동시 생성에도 유일한 번호를 보장한다
    // (기존 "최신 번호 읽고 +1" read-then-write의 동시성 중복 버그 제거 — Procurement PO와 동일 방식).
    // 포맷은 기존과 동일(SO-{year}-4자리). 롤백 시 소비된 nextval로 번호 갭이 생길 수 있으나 정상(유일성 > 연속성).
    private String generateSoNumber() {
        int year = Year.now(clock).getValue();
        long seq = salesOrderRepository.nextSoNumberSequence().longValue();
        return String.format("SO-%d-%04d", year, seq);
    }
}
