package com.pkm.salesbackend.domain.dashboard.service;

import com.pkm.salesbackend.domain.dashboard.dto.response.BranchTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.dto.response.TodoTab;
import com.pkm.salesbackend.domain.dashboard.mapper.DashboardMapper;
import com.pkm.salesbackend.domain.dashboard.mapper.DashboardMapper.LineSummary;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.domain.so.exception.InvalidRequestException;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineRepository;
import com.pkm.salesbackend.domain.so.repository.SalesOrderLineSummaryView;
import com.pkm.salesbackend.domain.so.repository.SalesOrderRepository;
import com.pkm.salesbackend.domain.so.service.SalesUserGuard;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BranchDashboardServiceImpl implements BranchDashboardService {

    private static final TodoTab DEFAULT_TAB = TodoTab.PENDING_APPROVAL;
    private static final int DEFAULT_SIZE = 7;
    private static final int MAX_SIZE = 20;

    private final Clock clock;
    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderLineRepository salesOrderLineRepository;
    private final SalesUserGuard userGuard;
    private final DashboardMapper dashboardMapper;
    private final PlatformTransactionManager txManager;

    // 외부 통신(User 조회)은 트랜잭션 밖, DB 구간만 짧은 읽기 tx로 감싼다(컨벤션: 외부 통신은 tx 밖).
    private TransactionTemplate readTx;

    @PostConstruct
    private void initTransactionTemplates() {
        this.readTx = new TransactionTemplate(txManager);
        this.readTx.setReadOnly(true);
    }

    @Override
    public BranchTodoListResponse getBranchTodos(String tabParam, Integer pageParam, Integer sizeParam, Boolean force) {
        // 0. 파라미터 검증 — 캐시 미도입이라 force=true 금지(호출 측이 안내 문구를 띄움).
        if (Boolean.TRUE.equals(force)) {
            throw new InvalidRequestException(
                    "force: 캐시를 도입하지 않아 강제 새로고침(force=true)을 지원하지 않습니다.");
        }
        TodoTab tab = parseTab(tabParam);
        int page = resolvePage(pageParam);
        int size = resolveSize(sizeParam);

        // 1. 요청자 — 외부 호출(트랜잭션 밖). 지점 사용자(BRANCH_*)만, 자기 소속 창고로 한정.
        //    role/tenancyId null 등 외부 데이터 결함은 가드가 4xx(403)로 fail-fast 한다(5xx 차단).
        UserInfo user = userGuard.requireBranchUser("지점 대시보드 할 일 조회는 지점 사용자만 가능합니다.");
        String warehouseCode = userGuard.requireBranchWarehouse(
                user, "소속 지점(창고)이 없는 사용자는 지점 대시보드를 조회할 수 없습니다.");

        // 2. [읽기 tx] 탭 카운트 2종 + 요청 탭 오프셋 페이지(최신→오래된 순) + 라인 요약 — 외부 호출 없음.
        return readTx.execute(txStatus -> {
            long pendingApprovalCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatus(warehouseCode, Status.DRAFT);
            long delayedArrivalCount = salesOrderRepository
                    .countByFromWarehouseCodeAndStatus(warehouseCode, Status.SHIPPED);

            // 최신→오래된 순(기준 시각 DESC) — 가장 최근 할 일이 위로, 가장 오래된(지연된) 할 일이 아래로.
            // id를 tie-breaker(DESC)로 결정적 순서 보장 → 페이지 경계에서 중복·누락 방지.
            String sortField = tab == TodoTab.PENDING_APPROVAL ? "draftAt" : "shippedAt";
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sortField, "id"));
            Page<SalesOrder> orders = salesOrderRepository
                    .findByFromWarehouseCodeAndStatus(warehouseCode, tab.status(), pageable);

            Map<String, LineSummary> summaries = loadLineSummaries(
                    orders.getContent().stream().map(SalesOrder::getSoNumber).toList());

            OffsetDateTime now = OffsetDateTime.now(clock);
            return dashboardMapper.toBranchTodoListResponse(
                    now, tab, pendingApprovalCount, delayedArrivalCount, orders, summaries);
        });
    }

    /** 상위 N건(≤20)의 라인을 1쿼리로 모아 soNumber별 요약(첫 부품명·라인 수·총수량)으로 폴딩 — N+1 회피. */
    private Map<String, LineSummary> loadLineSummaries(List<String> soNumbers) {
        if (soNumbers.isEmpty()) return Map.of();
        Map<String, LineSummary> map = new HashMap<>();
        // 프로젝션은 (soNumber, lineNo) 순 — 각 soNumber의 첫 행이 첫 부품(첫 부품명 유지).
        for (SalesOrderLineSummaryView v : salesOrderLineRepository.findSummaryViews(soNumbers)) {
            map.merge(v.getSoNumber(),
                    new LineSummary(v.getNameSnapshot(), 1, v.getQuantity()),
                    (cur, add) -> new LineSummary(
                            cur.firstName(), cur.lineCount() + 1, cur.totalQuantity() + add.totalQuantity()));
        }
        return map;
    }

    private TodoTab parseTab(String tabParam) {
        if (tabParam == null || tabParam.isBlank()) return DEFAULT_TAB;
        try {
            return TodoTab.valueOf(tabParam.trim());
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException(
                    "tab: must be one of [PENDING_APPROVAL, DELAYED_ARRIVAL]");
        }
    }

    private int resolvePage(Integer pageParam) {
        int page = pageParam == null ? 0 : pageParam;
        if (page < 0) {
            throw new InvalidRequestException("page: 0 이상만 가능합니다.");
        }
        return page;
    }

    private int resolveSize(Integer sizeParam) {
        int size = sizeParam == null ? DEFAULT_SIZE : sizeParam;
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidRequestException("size: 1 이상 " + MAX_SIZE + " 이하만 가능합니다.");
        }
        return size;
    }
}
