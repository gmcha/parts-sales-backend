package com.pkm.salesbackend.global.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    /**
     * 상태 한정 삭제 — abort(업무 실패)는 우리가 선점한 IN_PROGRESS 행만 지운다.
     * COMPLETED 행까지 지우면 replay 이력이 사라져 중복 실행 경로가 다시 열린다.
     */
    void deleteByIdempotencyKeyAndStatus(String idempotencyKey, IdempotencyStatus status);
}
