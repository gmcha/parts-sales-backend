package com.pkm.salesbackend.domain.dashboard.service;

import com.pkm.salesbackend.domain.dashboard.dto.LineSummary;
import com.pkm.salesbackend.domain.dashboard.dto.response.BranchTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.dto.response.TodoTab;
import com.pkm.salesbackend.domain.dashboard.mapper.DashboardMapper;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;
import com.pkm.salesbackend.domain.so.exception.ForbiddenRoleException;
import com.pkm.salesbackend.domain.so.exception.InvalidRequestException;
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
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BranchDashboardServiceImpl implements BranchDashboardService {

    private static final TodoTab DEFAULT_TAB = TodoTab.PENDING_APPROVAL;
    private static final int DEFAULT_SIZE = 7;
    private static final int MAX_SIZE = 20;

    /** ADMIN이 할 일을 전 지점 합산으로 조회하려고 보내는 warehouseCode 센티넬(대소문자 무시). */
    private static final String ALL_WAREHOUSES = "ALL";

    private final Clock clock;
    private final SalesOrderRepository salesOrderRepository;
    private final DashboardLineSummaryLoader lineSummaryLoader;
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
    public BranchTodoListResponse getBranchTodos(
            String tabParam, String warehouseCodeParam, Integer pageParam, Integer sizeParam, Boolean force) {
        // 0. 파라미터 검증 — 캐시 미도입이라 force=true 금지(호출 측이 안내 문구를 띄움).
        if (Boolean.TRUE.equals(force)) {
            throw new InvalidRequestException(
                    "force: 캐시를 도입하지 않아 강제 새로고침(force=true)을 지원하지 않습니다.");
        }
        TodoTab tab = parseTab(tabParam);
        int page = resolvePage(pageParam);
        int size = resolveSize(sizeParam);

        // 1. 요청자 — 외부 호출(트랜잭션 밖). 조회 대상 지점(창고)을 역할에 따라 해소한다.
        //    role/tenancyId null 등 외부 데이터 결함은 가드가 4xx(403)로 fail-fast 한다(5xx 차단).
        UserInfo user = userGuard.currentUser();
        String warehouseCode = resolveWarehouseCode(user, warehouseCodeParam);

        // 2. [읽기 tx] 탭 카운트 2종 + 요청 탭 오프셋 페이지(최신→오래된 순) + 라인 요약 — 외부 호출 없음.
        //    warehouseCode == null → ADMIN '전체' 모드: 창고 한정 없이 전 지점 합산.
        boolean allWarehouses = warehouseCode == null;
        return readTx.execute(txStatus -> {
            long pendingApprovalCount = allWarehouses
                    ? salesOrderRepository.countByStatus(Status.DRAFT)
                    : salesOrderRepository.countByFromWarehouseCodeAndStatus(warehouseCode, Status.DRAFT);
            long delayedArrivalCount = allWarehouses
                    ? salesOrderRepository.countByStatus(Status.SHIPPED)
                    : salesOrderRepository.countByFromWarehouseCodeAndStatus(warehouseCode, Status.SHIPPED);

            // 최신→오래된 순(기준 시각 DESC) — 가장 최근 할 일이 위로, 가장 오래된(지연된) 할 일이 아래로.
            // id를 tie-breaker(DESC)로 결정적 순서 보장 → 페이지 경계에서 중복·누락 방지.
            String sortField = tab == TodoTab.PENDING_APPROVAL ? "draftAt" : "shippedAt";
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sortField, "id"));
            Page<SalesOrder> orders = allWarehouses
                    ? salesOrderRepository.findByStatus(tab.status(), pageable)
                    : salesOrderRepository.findByFromWarehouseCodeAndStatus(warehouseCode, tab.status(), pageable);

            Map<String, LineSummary> summaries = lineSummaryLoader.load(
                    orders.getContent().stream().map(SalesOrder::getSoNumber).toList());

            OffsetDateTime now = OffsetDateTime.now(clock);
            return dashboardMapper.toBranchTodoListResponse(
                    now, tab, pendingApprovalCount, delayedArrivalCount, orders, summaries);
        });
    }

    /**
     * 조회 대상 지점(창고) 코드를 역할에 따라 해소한다.
     * <ul>
     *   <li>BRANCH_* — 본인 소속 창고(tenancyId)로 한정. warehouseCode 파라미터는 무시(타 지점 열람 차단).</li>
     *   <li>ADMIN — 조회할 지점을 warehouseCode로 명시해야 한다(없으면 400). 'ALL'(대소문자 무시)이면 전 지점 합산을 뜻하며 {@code null}을 반환한다.</li>
     *   <li>그 외(HQ_MANAGER·HQ_STAFF 등) — 403.</li>
     * </ul>
     *
     * @return 집계 대상 창고 코드. ADMIN '전체'(ALL) 모드면 {@code null}(전 지점 합산).
     */
    private String resolveWarehouseCode(UserInfo user, String warehouseCodeParam) {
        if (userGuard.isBranch(user)) {
            return userGuard.requireBranchWarehouse(
                    user, "소속 지점(창고)이 없는 사용자는 지점 대시보드를 조회할 수 없습니다.");
        }
        if ("ADMIN".equals(user.role())) {
            if (warehouseCodeParam == null || warehouseCodeParam.isBlank()) {
                throw new InvalidRequestException(
                        "warehouseCode: ADMIN은 조회할 지점(창고) 코드를 지정해야 합니다.");
            }
            String trimmed = warehouseCodeParam.trim();
            // ADMIN 전용 — 'ALL'이면 특정 지점 한정 없이 전 지점 합산 모드(null 반환).
            if (ALL_WAREHOUSES.equalsIgnoreCase(trimmed)) {
                return null;
            }
            return trimmed;
        }
        throw new ForbiddenRoleException(
                "지점 대시보드 할 일 조회는 지점 사용자 또는 ADMIN만 가능합니다.");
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
