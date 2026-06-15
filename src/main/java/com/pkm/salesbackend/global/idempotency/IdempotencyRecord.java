package com.pkm.salesbackend.global.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * 위험 명령(발주 승인=출고·입고)의 멱등 처리 레코드. 키 컬럼 UNIQUE로 dedup·in-flight를 DB가 원자적으로 보장한다(에러표준 §11.2).
 *
 * <p>참고: 컨벤션 SQL은 {@code response_headers}(Location류 화이트리스트)를 두지만, approve/deliver는
 * PATCH라 Location 같은 리소스 의미 헤더가 없어 저장할 헤더가 없다 → 컬럼을 두지 않는다.
 * 응답 본문은 1~2KB 수준이라 VARCHAR(4000)로 충분하다(JSONB 대신 H2/PG 양쪽 호환).
 */
@Entity
@Table(name = "idempotency_record",
        uniqueConstraints = @UniqueConstraint(name = "uq_idempotency_key", columnNames = "idempotency_key"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, length = 255)
    private String idempotencyKey;

    // method+path+body(JSON)의 SHA-256 hex(64자). 같은 키·다른 payload(키 재사용) 탐지용.
    @Column(name = "request_fingerprint", nullable = false, length = 64)
    private String requestFingerprint;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IdempotencyStatus status;

    // COMPLETED 시 저장 — replay에 쓰는 원응답 상태·본문.
    @Column(name = "response_status")
    private Integer responseStatus;

    // 무제한 text — 컨벤션 §11.2의 JSONB와 동형(응답 본문 길이에 cap을 두지 않아 complete()가 길이로 실패하지 않게).
    @Column(name = "response_body", columnDefinition = "text")
    private String responseBody;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    private IdempotencyRecord(String key, String fingerprint, OffsetDateTime now) {
        this.idempotencyKey = key;
        this.requestFingerprint = fingerprint;
        this.status = IdempotencyStatus.IN_PROGRESS;
        this.createdAt = now;
    }

    /** 처리 시작 — IN_PROGRESS로 선점. 시각은 서비스가 Clock(KST)로 만들어 넘긴다. */
    public static IdempotencyRecord inProgress(String key, String fingerprint, OffsetDateTime now) {
        return new IdempotencyRecord(key, fingerprint, now);
    }

    /** 업무 처리 성공 후 COMPLETED로 전이하며 원응답(status/body)을 저장한다(replay용). */
    public void complete(int responseStatus, String responseBody) {
        this.status = IdempotencyStatus.COMPLETED;
        this.responseStatus = responseStatus;
        this.responseBody = responseBody;
    }

    public boolean isCompleted() {
        return this.status == IdempotencyStatus.COMPLETED;
    }
}
