package com.pkm.salesbackend.domain.so.service;

/**
 * Sales 서비스가 userbackend 작업 이력 API({@code POST /api/activities})에 기록하는 작업 종류.
 *
 * <p>작업 이력 설계서의 17종 action 중 Sales가 발생시키는 8종만 정의한다. enum 이름이 곧 API의
 * {@code action} 문자열이다. {@code category}는 서버(userbackend)가 action에서 파생하므로 보내지 않는다.
 *
 * <ul>
 *   <li>{@link #SO_CREATE} — 발주 요청 임시저장(DRAFT 생성)</li>
 *   <li>{@link #SO_UPDATE} — DRAFT 수정</li>
 *   <li>{@link #SO_SUBMIT} — DRAFT 제출(REQUESTED 전이)</li>
 *   <li>{@link #SO_APPROVE} — 발주 요청 승인</li>
 *   <li>{@link #SO_REJECT} — 발주 요청 거절</li>
 *   <li>{@link #SO_CANCEL} — 발주 요청 취소</li>
 *   <li>{@link #GR_RECEIVE} — 입고 처리(도착 등록) — SO와 달리 부품·수량을 라인별로 1건씩 기록</li>
 *   <li>{@link #HQ_ISSUE} — 본사 승인 시 출고 처리(SHIPPED 전이) — GR_RECEIVE와 동일하게 라인별 1건씩 기록</li>
 * </ul>
 *
 * <p>⚠️ {@code HQ_ISSUE}는 설계서 17종 표(출고 = {@code GI_ISSUE})에 없는 값이다. userbackend가
 * 이 action을 수용하는지 확인 필요 — 미수용 시 best-effort로 조용히 무시되어 이력이 남지 않는다.
 */
public enum SalesActivityAction {
    SO_CREATE,
    SO_UPDATE,
    SO_SUBMIT,
    SO_APPROVE,
    SO_REJECT,
    SO_CANCEL,
    GR_RECEIVE,
    HQ_ISSUE
}
