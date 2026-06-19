package com.pkm.salesbackend.global.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * 멱등 레코드 만료 정리(에러표준 §10.2 — 보존 24h, DB 네이티브 TTL 없음 → 배치로 정리).
 * 보존창을 넘긴 행(COMPLETED replay 만료분 + 잔존 IN_PROGRESS)을 주기 삭제해 테이블 무한 증가를 막는다.
 *
 * <p>staleness takeover(§10.5, {@link IdempotencyService})와 짝: takeover는 "다음 요청이 오면" 고아를 즉시
 * 재선점하고, 이 배치는 "요청이 다시 오지 않는" 고아·만료 COMPLETED를 시간 기준으로 청소한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyCleanup {

    // 보존창 — 클라 재시도 윈도우와 일치(§10.2). createdAt이 이보다 오래된 행을 삭제한다.
    private static final Duration RETENTION = Duration.ofHours(24);

    private final IdempotencyRecordRepository repository;
    private final Clock clock;   // 시각 단일 소스(KST) — 테스트 고정 가능

    /** 매시 정각 실행. 보존창 만료 행을 일괄 삭제한다. */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void purgeExpired() {
        OffsetDateTime threshold = OffsetDateTime.now(clock).minus(RETENTION);
        int deleted = repository.deleteByCreatedAtBefore(threshold);
        if (deleted > 0) {
            log.info("멱등 레코드 만료 정리 — {}건 삭제 (createdAt < {})", deleted, threshold);
        }
    }
}
