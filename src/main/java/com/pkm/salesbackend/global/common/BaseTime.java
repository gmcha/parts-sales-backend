package com.pkm.salesbackend.global.common;


import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.OffsetDateTime;
import java.util.Objects;

@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseTime {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /**
     * 연관 행(예: 자식 라인)만 변경되어 이 엔티티 자신은 dirty가 아닐 때,
     * updatedAt을 갱신해 엔티티를 dirty로 만든다(UPDATE 유발 → @LastModifiedDate 재기록).
     *
     * <p>외부에서 직접 부르지 말고 도메인 메서드(예: {@code SalesOrder#touch})를 통해 사용한다.
     */
    protected void markUpdated(OffsetDateTime now) {
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

}