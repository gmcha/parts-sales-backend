package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.dto.response.BranchSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.HqSalesOrderKpiResponse;
import com.pkm.salesbackend.domain.so.dto.response.OrderItemStockResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderApproveRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderAvailabilityResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderCreateRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderDetailResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderFormResponse;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderListResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderRejectRequest;
import com.pkm.salesbackend.domain.so.dto.response.SalesOrderResponse;
import com.pkm.salesbackend.domain.so.dto.request.SalesOrderSearchCondition;
import com.pkm.salesbackend.global.common.PageResponse;
import org.springframework.data.domain.Pageable;

public interface SalesOrderService {
    PageResponse<SalesOrderListResponse> getSalesOrders(
            String userSub, SalesOrderSearchCondition condition, Pageable pageable);

    /** 테스트/디버그용 — 발주 전체를 원본 SalesOrderResponse로 덤프. */
    PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable);

    SalesOrderFormResponse getCreateForm(String userSub);

    /**
     * 발주 등록/수정(DRAFT) 폼에서 아이템 1건 선택 시 호출. 지점(BRANCH_*)만 가능.
     * 선택한 부품 정보(Item 도메인: 부품명·SKU·단위)와 요청자 소속 창고 기준 재고(Inventory 도메인: 현재고·안전재고)를 합쳐 반환한다.
     * warehouseCode는 요청자 소속 창고(tenancyId)와 일치해야 하며, 불일치 시 접근이 거부된다(403).
     * 선택한 sku가 Item에 없으면 422.
     */
    OrderItemStockResponse getFormItemStock(String userSub, String sku, String warehouseCode);

    /**
     * 발주 요청 상세 조회.
     * @param includeStock true면 라인별 재고를 Inventory에서 조회해 채우고, false면 Inventory를 호출하지 않고 stock=null로 반환.
     */
    SalesOrderDetailResponse getSalesOrderDetail(String userSub, String soNumber, boolean includeStock);

    /**
     * 발주 승인용 가용성 점검. 본사 의사결정자(ADMIN·HQ_MANAGER)만 가능.
     * 선택한 출고 후보 창고(warehouseCode)가 발주 라인별 요청 수량을 가용재고로 충족하는지 sku별로 판정하고,
     * 발주서 전체 부족(부족 라인 수·총 부족 수량·승인 가능 여부)을 집계한다.
     * 판정은 현재고가 아니라 가용재고 기준이며, 재고행 없는 sku는 availableStock=0으로 정규화한다.
     * 창고가 없거나 비활성이면 422(SO_WAREHOUSE_NOT_FOUND).
     */
    SalesOrderAvailabilityResponse checkAvailability(String userSub, String soNumber, String warehouseCode);

    SalesOrderResponse createSalesOrder(String userSub, SalesOrderCreateRequest request);

    SalesOrderResponse updateDraft(String userSub, String soNumber, SalesOrderCreateRequest request);

    SalesOrderResponse submitSalesOrder(String userSub, String soNumber);

    /**
     * 발주 요청 승인(=출고). 본사(ADMIN·HQ_MANAGER)만 가능.
     * 출고 창고(toWarehouse) 존재·활성 검증 → 라인별 재고 충분 검증 → Inventory 출고 처리(재고 차감)
     * → SalesOrder를 SHIPPED로 전이하고 approved*·shippedAt·toWarehouse 스냅샷을 기록한다.
     * <p>위험 명령(출고)이므로 Idempotency-Key가 필수다(멱등성 §11). 누락 시 428, 완료 재요청은 원응답 replay.
     */
    SalesOrderResponse approveSalesOrder(String userSub, String soNumber,
                                         SalesOrderApproveRequest request, String idempotencyKey);

    /**
     * 입고 등록(=수령). 지점 사용자(BRANCH_*)가 본인 소속 창고의 SHIPPED 발주를 DELIVERED로 전이한다.
     * 전량 도착 가정 — 각 라인 fulfilledQuantity를 quantity와 동일하게 채우고 received* 스냅샷을 기록한다.
     * <p>위험 명령(입고)이므로 Idempotency-Key가 필수다(멱등성 §11). 누락 시 428, 완료 재요청은 원응답 replay.
     */
    SalesOrderResponse deliverSalesOrder(String userSub, String soNumber, String idempotencyKey);

    /**
     * 본사(HQ) 화면 발주 KPI 2종 집계. 본사(ADMIN·HQ_*)만 조회 가능.
     * 전 지점 전역 집계 — 활성 발주 수(DRAFT·CANCELED·REJECTED 제외)와 승인 대기 수(REQUESTED).
     */
    HqSalesOrderKpiResponse getHqKpis(String userSub);

    /**
     * 지점(Branch) 화면 발주 KPI 3종 집계. 지점(BRANCH_*)만 조회 가능하며 자기 소속 창고 발주만 집계한다.
     * 전체 발주 수(CANCELED·REJECTED 제외, DRAFT 포함)·승인 대기(REQUESTED)·도착 대기(SHIPPED).
     */
    BranchSalesOrderKpiResponse getBranchKpis(String userSub);

    /**
     * DRAFT 발주 요청 삭제. 지점(BRANCH_*)이 본인 소속 창고의 DRAFT를 삭제한다.
     * 연관 SalesOrderLine도 함께 삭제(cascade)된다. DRAFT가 아니면 삭제할 수 없다.
     */
    void deleteDraft(String userSub, String soNumber);

    /**
     * 발주 요청 취소(REQUESTED → CANCELED). 지점 매니저(BRANCH_MANAGER)가 본인 소속 창고의 REQUESTED를 취소한다.
     * canceled* 스냅샷을 기록한다.
     */
    SalesOrderResponse cancelSalesOrder(String userSub, String soNumber);

    /**
     * 발주 요청 거절(REQUESTED → REJECTED). 본사(ADMIN·HQ_MANAGER)가 승인의 반대로 거절한다.
     * rejected* 스냅샷을 기록한다.
     */
    SalesOrderResponse rejectSalesOrder(String userSub, String soNumber, SalesOrderRejectRequest request);
}
