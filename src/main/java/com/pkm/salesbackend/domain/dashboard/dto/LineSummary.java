package com.pkm.salesbackend.domain.dashboard.dto;

/**
 * soNumber별 라인 요약 — 첫 부품명(첫 행)·라인 수·총수량.
 * 로더(라인 프로젝션 폴딩)와 매퍼(카드 응답 조립)가 함께 참조하는 공용 중간 타입.
 */
public record LineSummary(String firstName, int lineCount, long totalQuantity) {}
