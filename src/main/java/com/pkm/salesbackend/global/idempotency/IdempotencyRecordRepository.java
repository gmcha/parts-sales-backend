package com.pkm.salesbackend.global.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    /**
     * 상태 한정 삭제 — abort(업무 실패)는 우리가 선점한 IN_PROGRESS 행만 지운다.
     * COMPLETED 행까지 지우면 replay 이력이 사라져 중복 실행 경로가 다시 열린다.
     */
    void deleteByIdempotencyKeyAndStatus(String idempotencyKey, IdempotencyStatus status);

    /**
     * 보존창(24h) 만료 행 일괄 삭제(§10.2 만료 배치). 엔티티 로드 없이 bulk DELETE.
     * createdAt 기준 — COMPLETED(replay 윈도우 만료분) + 잔존 IN_PROGRESS 모두 정리한다.
     */
    @Modifying
    @Query("delete from IdempotencyRecord r where r.createdAt < :threshold")
    int deleteByCreatedAtBefore(@Param("threshold") OffsetDateTime threshold);
}
