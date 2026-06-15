package com.pkm.salesbackend.global.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/**
 * 멱등 레코드의 IN_PROGRESS 선점/해제를 호출자(업무) 트랜잭션과 분리(REQUIRES_NEW)해 수행한다.
 *
 * <ul>
 *   <li>{@code insertInProgress} — 즉시 commit해 동시 중복 요청이 곧바로 in-flight(409)를 보게 한다.
 *       또 UNIQUE 위반(경쟁)이 업무 트랜잭션을 오염시키지 않도록 격리한다(에러표준 §11.5: Postgres UNIQUE 위반은 tx abort).</li>
 *   <li>{@code delete} — 업무 처리 실패 시 IN_PROGRESS 흔적을 지워 재시도가 깨끗하게 다시 시작되게 한다.</li>
 * </ul>
 *
 * <p>REQUIRES_NEW가 프록시를 통해 적용되도록 {@link IdempotencyService}와 분리된 별도 빈으로 둔다(self-invocation 회피).
 */
@Component
@RequiredArgsConstructor
public class IdempotencyStore {

    private final IdempotencyRecordRepository repository;

    /**
     * IN_PROGRESS 레코드를 새 트랜잭션으로 즉시 저장·commit한다.
     * 키 UNIQUE 위반 시 {@code DataIntegrityViolationException}을 던지며, 이 새 트랜잭션만 롤백된다(업무 tx는 무사).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insertInProgress(String key, String fingerprint, OffsetDateTime now) {
        repository.saveAndFlush(IdempotencyRecord.inProgress(key, fingerprint, now));
    }

    /**
     * IN_PROGRESS 흔적만 제거(업무 실패 시). 업무 tx 롤백과 무관하게 독립 commit되도록 새 트랜잭션으로 수행.
     * 상태를 IN_PROGRESS로 한정해 COMPLETED(replay 가능) 행은 절대 건드리지 않는다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void delete(String key) {
        repository.deleteByIdempotencyKeyAndStatus(key, IdempotencyStatus.IN_PROGRESS);
    }
}
