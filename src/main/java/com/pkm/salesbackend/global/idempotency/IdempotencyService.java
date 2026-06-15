package com.pkm.salesbackend.global.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;

/**
 * 위험 명령 멱등 처리 오케스트레이션(에러표준 §11). 호출 패턴:
 *
 * <pre>
 * String fp = idempotency.fingerprint("PATCH", path, body);
 * Optional&lt;Resp&gt; replay = idempotency.beginOrReplay(key, fp, Resp.class);
 * if (replay.isPresent()) return replay.get();          // 완료 재요청 → 원응답 replay
 * try {
 *     ...업무 처리...
 *     idempotency.complete(key, 200, response);          // 업무 tx와 원자적으로 COMPLETED 저장
 *     return response;
 * } catch (RuntimeException e) {
 *     idempotency.abort(key);                            // 실패 → IN_PROGRESS 제거(재시도 깨끗)
 *     throw e;
 * }
 * </pre>
 *
 * <p>흐름은 §11.4 매트릭스를 따른다: 신규=처리, 완료=replay, in-flight=409, payload 불일치=422, 키 누락=428.
 * IN_PROGRESS를 새 트랜잭션으로 선점(즉시 commit)하므로 동시 중복은 즉시 409를 본다(비블로킹 변형).
 * complete는 업무 트랜잭션 안에서 수행돼 상태 전이와 함께 원자적으로 커밋된다.
 *
 * <p>fingerprint는 수신 raw 바이트가 아니라 파싱된 DTO의 재직렬화(canonical-ish)로 만든다 →
 * 키 순서·공백 차이를 흡수한다(§11.3 선택적 하드닝).
 */
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final IdempotencyStore store;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /**
     * caller+method+path+body(JSON) → SHA-256 hex. body가 null이면(본문 없는 명령) 빈 문자열로 처리.
     * <p>호출자 식별자(caller)를 포함해, 다른 principal이 같은 키를 제시해도 fingerprint가 달라져
     * 남의 완료 응답을 replay로 가로채지 못하게 한다(cross-principal replay 차단 — 불일치 시 422).
     */
    public String fingerprint(String caller, String method, String path, Object body) {
        String raw = caller + "\n" + method + " " + path + "\n"
                + (body == null ? "" : jsonMapper.writeValueAsString(body));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 미지원 환경", e); // 표준 JDK엔 항상 존재
        }
    }

    /**
     * 멱등 처리 시작.
     * @return {@code Optional.empty()} → 신규(PROCEED). 호출자가 업무 처리 후 complete()/abort()를 책임진다.<br>
     *         {@code Optional.of(body)} → 동일 키 완료건. 저장된 응답을 그대로 돌려준다(replay).
     * @throws IdempotencyKeyRequiredException 428 — 키 누락
     * @throws ConcurrentRequestException 409 — 같은 키 처리 중(in-flight)
     * @throws IdempotencyKeyMismatchException 422 — 같은 키·다른 payload
     */
    public <T> Optional<T> beginOrReplay(String key, String fingerprint, Class<T> responseType) {
        if (key == null || key.isBlank()) {
            throw new IdempotencyKeyRequiredException("이 명령에는 Idempotency-Key 헤더가 필요합니다.");
        }

        Optional<IdempotencyRecord> existing = repository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            return decide(existing.get(), fingerprint, responseType);
        }

        try {
            store.insertInProgress(key, fingerprint, OffsetDateTime.now(clock));
            return Optional.empty(); // PROCEED — 우리가 IN_PROGRESS 행의 소유자
        } catch (DataIntegrityViolationException race) {
            // 경쟁: read~insert 사이 다른 요청이 먼저 선점. 다시 읽어 매트릭스대로 분기.
            IdempotencyRecord now = repository.findByIdempotencyKey(key)
                    .orElseThrow(() -> race);
            return decide(now, fingerprint, responseType);
        }
    }

    private <T> Optional<T> decide(IdempotencyRecord record, String fingerprint, Class<T> responseType) {
        if (!record.getRequestFingerprint().equals(fingerprint)) {
            throw new IdempotencyKeyMismatchException(
                    "같은 Idempotency-Key로 다른 요청이 전송되었습니다(payload 불일치).");
        }
        if (record.isCompleted()) {
            return Optional.of(jsonMapper.readValue(record.getResponseBody(), responseType));
        }
        throw new ConcurrentRequestException("같은 요청이 처리 중입니다. 잠시 후 다시 시도해 주세요.");
    }

    /**
     * 업무 성공 시 — 호출자(업무) 트랜잭션 안에서 COMPLETED + 원응답을 저장한다(상태 전이와 원자적 커밋).
     * <p>{@code MANDATORY} — 반드시 호출자 트랜잭션 안에서 실행돼야 한다. 트랜잭션 없이 호출되면
     * 즉시 예외로 막아(더티 체킹이 묻혀 레코드가 IN_PROGRESS로 남아 영구 409가 되는 것을 방지) 빠르게 실패한다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void complete(String key, int responseStatus, Object responseBody) {
        IdempotencyRecord record = repository.findByIdempotencyKey(key)
                .orElseThrow(() -> new IllegalStateException("멱등 레코드를 찾을 수 없습니다: " + key));
        record.complete(responseStatus, jsonMapper.writeValueAsString(responseBody));
    }

    /** 업무 실패 시 — IN_PROGRESS 흔적을 새 트랜잭션으로 제거해 재시도가 깨끗하게 다시 시작되게 한다. */
    public void abort(String key) {
        store.delete(key);
    }
}
