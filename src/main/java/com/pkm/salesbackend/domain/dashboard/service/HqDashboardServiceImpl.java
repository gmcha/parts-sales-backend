package com.pkm.salesbackend.domain.dashboard.service;

import com.pkm.salesbackend.domain.dashboard.dto.LineSummary;
import com.pkm.salesbackend.domain.dashboard.dto.response.HqTodoListResponse;
import com.pkm.salesbackend.domain.dashboard.mapper.DashboardMapper;
import com.pkm.salesbackend.domain.so.entity.SalesOrder;
import com.pkm.salesbackend.domain.so.entity.Status;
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
public class HqDashboardServiceImpl implements HqDashboardService {

    private static final int DEFAULT_SIZE = 7;
    private static final int MAX_SIZE = 20;

    /** 본사 사용자가 할 일을 전 지점 합산으로 조회하려고 보내는 warehouseCode 센티넬(대소문자 무시). */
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
    public HqTodoListResponse getHqTodos(String warehouseCodeParam, Integer pageParam, Integer sizeParam, Boolean force) {
        // 0. 파라미터 검증 — 캐시 미도입이라 force=true 금지(호출 측이 안내 문구를 띄움).
        if (Boolean.TRUE.equals(force)) {
            throw new InvalidRequestException(
                    "force: 캐시를 도입하지 않아 강제 새로고침(force=true)을 지원하지 않습니다.");
        }
        int page = resolvePage(pageParam);
        int size = resolveSize(sizeParam);

        // 1. 요청자 — 외부 호출(트랜잭션 밖). 본사 사용자(ADMIN·HQ_*)만.
        //    role null 등 외부 데이터 결함은 가드가 4xx(403)로 fail-fast 한다(5xx 차단).
        UserInfo user = userGuard.currentUser();
        userGuard.requireHq(user, "본사 대시보드 할 일 조회는 본사 사용자(ADMIN·HQ)만 가능합니다.");
        // 집계 스코프 — 없음/공백·ALL이면 전 지점 전역(null), 특정 코드면 그 창고(fromWarehouseCode)로 한정.
        String warehouseCode = resolveWarehouseScope(warehouseCodeParam);

        // 2. [읽기 tx] 지점 승인 대기 카운트 + 오프셋 페이지(최신→오래된 순) + 라인 요약 — 외부 호출 없음.
        boolean allWarehouses = warehouseCode == null;
        return readTx.execute(txStatus -> {
            long branchApprovalCount = allWarehouses
                    ? salesOrderRepository.countByStatus(Status.REQUESTED)
                    : salesOrderRepository.countByFromWarehouseCodeAndStatus(warehouseCode, Status.REQUESTED);

            // 최신→오래된 순(requested_at DESC) — 가장 최근 요청이 위로, 가장 오래된(지연된) 요청이 아래로.
            // id를 tie-breaker(DESC)로 결정적 순서 보장 → 페이지 경계에서 중복·누락 방지.
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "requestedAt", "id"));
            Page<SalesOrder> orders = allWarehouses
                    ? salesOrderRepository.findByStatus(Status.REQUESTED, pageable)
                    : salesOrderRepository.findByFromWarehouseCodeAndStatus(warehouseCode, Status.REQUESTED, pageable);

            Map<String, LineSummary> summaries = lineSummaryLoader.load(
                    orders.getContent().stream().map(SalesOrder::getSoNumber).toList());

            OffsetDateTime now = OffsetDateTime.now(clock);
            return dashboardMapper.toHqTodoListResponse(now, branchApprovalCount, orders, summaries);
        });
    }

    /**
     * 집계 대상 창고 코드를 해소한다(본사 역할 검증은 호출 측에서 이미 끝남).
     * 없음/공백 또는 'ALL'(대소문자 무시)이면 전 지점 전역 집계를 뜻하며 {@code null}을 반환하고,
     * 그 외에는 trim한 창고 코드를 그대로 반환한다(fromWarehouseCode 한정).
     *
     * @return 집계 대상 창고 코드. 전체(ALL)·미지정 모드면 {@code null}(전 지점 합산).
     */
    private String resolveWarehouseScope(String warehouseCodeParam) {
        if (warehouseCodeParam == null || warehouseCodeParam.isBlank()
                || ALL_WAREHOUSES.equalsIgnoreCase(warehouseCodeParam.trim())) {
            return null;
        }
        return warehouseCodeParam.trim();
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
