package com.pkm.salesbackend.infrastructure.user.service;

import com.pkm.salesbackend.domain.so.service.SalesUserClient;
import com.pkm.salesbackend.global.exception.ExternalServiceException;
import com.pkm.salesbackend.infrastructure.user.client.UserApiClient;
import com.pkm.salesbackend.infrastructure.user.dto.UserApiResponse;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/**
 * User 서비스 실 HTTP 구현체. {@code @Profile("!mock-user")} — mock-user 프로파일을 빼면 이 빈이 활성화되어
 * {@link MockSalesUserClient Mock}을 대체한다.
 *
 * <p>예외 매핑(통신 컨벤션 §3-3 — Mock 시맨틱 유지):
 * <ul>
 *   <li>404 → {@link Optional#empty()}: 인증 사용자에 대응하는 User 레코드 없음(도메인 의미 "없음" → 서비스가 404 USER_NOT_FOUND)</li>
 *   <li>그 외 4xx·5xx·타임아웃·연결 실패 → {@link ExternalServiceException}(핸들러가 503 + Retry-After)</li>
 * </ul>
 */
@Component
@Profile("!mock-user")
@RequiredArgsConstructor
public class SalesUserClientImpl implements SalesUserClient {

    private final UserApiClient userApiClient;

    @Override
    public Optional<UserInfo> findCurrentUser() {
        try {
            UserApiResponse r = userApiClient.getMe();
            if (r == null) {
                return Optional.empty();   // 바디 없음 방어 — "없음"으로 처리.
            }
            // Sales가 쓰는 필드만 도메인 DTO로 매핑(외부 스키마 격리). 외부 tenancyCode → 도메인 tenancyId.
            return Optional.of(new UserInfo(
                    r.employeeNumber(), r.name(), r.role(), r.tenancyType(), r.tenancyCode()));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new ExternalServiceException("User 서비스 /me 호출 실패", e);
        }
    }
}
