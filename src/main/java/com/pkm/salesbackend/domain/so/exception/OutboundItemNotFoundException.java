package com.pkm.salesbackend.domain.so.exception;

/**
 * 출고 창고가 해당 SKU를 미취급(재고 행 자체가 없음)이라 출고할 수 없을 때. → 404
 * 선검증을 두지 않으므로(단일 진실원본은 Inventory), 출고 처리(requestOutbound) 호출 시
 * Inventory의 "미취급(행 없음)" 응답을 인벤토리 클라이언트가 이 예외로 변환해 던진다.
 */
public class OutboundItemNotFoundException extends RuntimeException {
    public OutboundItemNotFoundException(String message) {
        super(message);
    }
}
