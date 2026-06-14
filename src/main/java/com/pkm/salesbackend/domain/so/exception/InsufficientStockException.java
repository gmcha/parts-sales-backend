package com.pkm.salesbackend.domain.so.exception;

/**
 * 출고 창고의 가용 재고가 부족해 승인(출고)할 수 없을 때. → 422
 * 선검증을 두지 않으므로(단일 진실원본은 Inventory), 출고 처리(requestOutbound) 호출 시
 * Inventory의 "가용 부족" 응답을 인벤토리 클라이언트가 이 예외로 변환해 던진다.
 */
public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(String message) {
        super(message);
    }
}
