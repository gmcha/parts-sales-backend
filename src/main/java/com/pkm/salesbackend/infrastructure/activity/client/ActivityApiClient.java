package com.pkm.salesbackend.infrastructure.activity.client;

import com.pkm.salesbackend.infrastructure.activity.dto.ActivityRecordRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * userbackend 작업 이력 API HTTP 호출 규약(@HttpExchange 선언형). 인프라 소유 — 도메인은 이 존재를 모른다.
 *
 * <p>{@code POST /api/activities} — 작업 이력 1건 기록. 작업자 신원은 전파된 JWT로 userbackend가 확정한다.
 * 성공 시 201(생성된 이력 본문)이나 Sales는 응답을 쓰지 않으므로 반환 타입은 {@code void}.
 */
@HttpExchange("/api/activities")
public interface ActivityApiClient {

    @PostExchange
    void record(@RequestBody ActivityRecordRequest request);
}
