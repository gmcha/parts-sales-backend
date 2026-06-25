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
            SalesOrderSearchCondition condition, Pageable pageable);

    /** 테스트/디버그용 — 발주 전체를 원본 SalesOrderResponse로 덤프. */
    PageResponse<SalesOrderResponse> getSalesOrderList(Pageable pageable);

    SalesOrderFormResponse getCreateForm();

    /**
     * 발주 등록/수정(DRAFT) 폼에서 아이템 1건 선택 시 호출. 지점(BRANCH_*)만 가능.
     * 선택한 부품 정보(Item 도메인: 부품명·SKU·단위)와 요청자 소속 창고 기준 재고(Inventory 도메인: 현재고·안전재고)를 합쳐 반환한다.
     * warehouseCode는 요청자 소속 창고(tenancyId)와 일치해야 하며, 불일치 시 접근이 거부된다(403).
     * 선택한 sku가 Item에 없으면 422.
     */
    OrderItemStockResponse getFormItemStock(String sku, String warehouseCode);

    /**
     * 발주 요청 상세 조회.
     * @param includeStock true면 라인별 재고를 Inventory에서 조회해 채우고, false면 Inventory를 호출하지 않고 stock=null로 반환.
     */
    SalesOrderDetailResponse getSalesOrderDetail(String soNumber, boolean includeStock);

    /**
     * 발주 승인용 가용성 점검. 본사 의사결정자(ADMIN·HQ_MANAGER)만 가능.
     * 선택한 출고 후보 창고(warehouseCode)가 발주 라인별 요청 수량을 가용재고로 충족하는지 sku별로 판정하고,
     * 발주서 전체 부족(부족 라인 수·총 부족 수량·승인 가능 여부)을 집계한다.
     * 판정은 현재고가 아니라 가용재고 기준이며, 재고행 없는 sku는 availableStock=0으로 정규화한다.
     * 창고가 없거나 비활성이면 422(SO_WAREHOUSE_NOT_FOUND).
     */
    SalesOrderAvailabilityResponse checkAvailability(String soNumber, String warehouseCode);

    SalesOrderResponse createSalesOrder(SalesOrderCreateRequest request);

    SalesOrderResponse updateDraft(String soNumber, SalesOrderCreateRequest request);

    SalesOrderResponse submitSalesOrder(String soNumber);

    /**
     * 발주 요청 승인(=출고). 본사(ADMIN·HQ_MANAGER)만 가능.
     * 출고 창고(toWarehouse) 존재·활성 검증 → 라인별 재고 충분 검증 → Inventory 출고 처리(재고 차감)
     * → SalesOrder를 SHIPPED로 전이하고 approved*·shippedAt·toWarehouse 스냅샷을 기록한다.
     * <p>위험 명령(출고)이라 멱등 처리한다(멱등성 §11). 멱등키는 선행 문서 soNumber를 서버가 사용한다
     * (규약 §2.3(a)·§4.1 — 프론트가 UUID를 만들지 않음). 완료 재요청은 원응답 replay.
     */
    SalesOrderResponse approveSalesOrder(String soNumber, SalesOrderApproveRequest request);

    /**
     * 입고 등록(=수령). 지점 사용자(BRANCH_*)가 본인 소속 창고의 SHIPPED 발주를 DELIVERED로 전이한다.
     * 전량 도착 가정 — 각 라인 fulfilledQuantity를 quantity와 동일하게 채우고 received* 스냅샷을 기록한다.
     * <p>위험 명령(입고)이라 멱등 처리한다(멱등성 §11). 멱등키는 선행 문서 soNumber를 서버가 사용한다
     * (규약 §2.3(a)·§4.1 — 프론트가 UUID를 만들지 않음). 완료 재요청은 원응답 replay.
     */
    SalesOrderResponse deliverSalesOrder(String soNumber);

    /**
     * 본사(HQ) 화면 발주 KPI 3종 집계. 본사(ADMIN·HQ_*)만 조회 가능.
     * warehouseCode 없음/공백·'ALL'(대소문자 무시)이면 전 지점 전역 집계, 특정 코드면 해당 창고(fromWarehouseCode) 한정 집계.
     * 활성 발주 수(DRAFT·CANCELED·REJECTED 제외)·승인 대기 수(REQUESTED)·최근 7일 판매 거절 수(rejectedAt 기준).
     */
    HqSalesOrderKpiResponse getHqKpis(String warehouseCode);

    /**
     * 지점(Branch) 화면 발주 KPI 3종 집계. 지점(BRANCH_*)과 ADMIN이 조회 가능하다.
     * BRANCH_*는 본인 소속 창고로 한정(warehouseCode 무시), ADMIN은 warehouseCode로 지정한 지점을 집계(없으면 400).
     * 그 외 역할은 403. 전체 발주 수(CANCELED·REJECTED 제외, DRAFT 포함)·승인 대기(REQUESTED)·도착 대기(SHIPPED).
     */
    BranchSalesOrderKpiResponse getBranchKpis(String warehouseCode);

    /**
     * DRAFT 발주 요청 삭제. 지점(BRANCH_*)이 본인 소속 창고의 DRAFT를 삭제한다.
     * 연관 SalesOrderLine도 함께 삭제(cascade)된다. DRAFT가 아니면 삭제할 수 없다.
     */
    void deleteDraft(String soNumber);

    /**
     * 발주 요청 취소(REQUESTED → CANCELED). 지점 매니저(BRANCH_MANAGER)가 본인 소속 창고의 REQUESTED를 취소한다.
     * canceled* 스냅샷을 기록한다.
     */
    SalesOrderResponse cancelSalesOrder(String soNumber);

    /**
     * 발주 요청 거절(REQUESTED → REJECTED). 본사(ADMIN·HQ_MANAGER)가 승인의 반대로 거절한다.
     * rejected* 스냅샷을 기록한다.
     */
    SalesOrderResponse rejectSalesOrder(String soNumber, SalesOrderRejectRequest request);
}
