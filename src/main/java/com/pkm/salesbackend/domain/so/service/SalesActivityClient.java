package com.pkm.salesbackend.domain.so.service;

/**
 * 작업 이력 기록 포트 — userbackend 작업 이력 API({@code POST /api/activities}) 대응. 인프라가 구현한다.
 *
 * <p>작업자 신원은 전파된 JWT의 {@code sub}로 userbackend가 직접 확정하므로 호출자가 식별자를 넘기지 않는다
 * (User 조회와 동일, Keycloak 컨벤션 §9·§12). {@code tenancyType}·{@code tenancyCode}도 userbackend가
 * 작업 시점 작업자 소속으로 스냅샷한다.
 *
 * <p><b>best-effort</b>: 작업 이력은 부가 기능이라 기록 실패가 본 작업(발주 생성/수정/승인 등)을 깨면 안 된다.
 * 구현체는 다운스트림 실패를 삼키고(로그만) 정상 반환한다 — 다른 외부 클라이언트(User·Item·Inventory)의
 * "실패 → 503" 규약과 의도적으로 다르다.
 */
public interface SalesActivityClient {

    /**
     * 작업 이력 1건을 기록한다. SO 계열 작업은 수량·부품 정보가 없으므로 action과 대상 문서만 보낸다.
     *
     * @param action     기록할 작업 종류
     * @param targetCode 대상 문서 식별자(발주 번호, 예: {@code SO-2026-0123})
     */
    void record(SalesActivityAction action, String targetCode);

    /**
     * 입출고 계열 작업 이력 1건을 부품·수량과 함께 기록한다({@code GR_RECEIVE} 입고 / {@code HQ_ISSUE} 출고).
     * SO 라인 단위로 호출하므로 라인이 N개면 N번 호출된다(설계서: {@code quantity}는 입고/출고일 때만 유효·필수).
     *
     * @param action     기록할 작업 종류(입출고 계열: {@code GR_RECEIVE}·{@code HQ_ISSUE})
     * @param targetCode 대상 문서 식별자(발주 번호, 예: {@code SO-2026-0123})
     * @param quantity   입출고 수량(1 이상)
     * @param itemId     부품 PK — Sales는 라인에 보관하지 않으므로 보통 {@code null}
     * @param itemSku    부품 코드(검색용)
     * @param itemName   부품명 스냅샷(검색용)
     */
    void recordItemMovement(SalesActivityAction action, String targetCode,
                            int quantity, Long itemId, String itemSku, String itemName);
}
