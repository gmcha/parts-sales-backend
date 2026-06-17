package com.pkm.salesbackend.infrastructure.user.service;

import com.pkm.salesbackend.domain.so.service.SalesUserClient;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
@Profile("mock-user")
public class MockSalesUserClient implements SalesUserClient {

    // key = preferred_username(= 사번, Keycloak 컨벤션 §12). 실 /me는 sub(UUID)로 User를 찾지만
    // Sales 목은 sub→User 매핑 테이블이 없어 사번으로 가짜 사용자를 찾는다 — 실 Keycloak 토큰과도 정합
    // (운영 토큰의 preferred_username == 사번).
    // tenancyId = User.tenancy_id. BRANCH 사용자는 tenancyId == Inventory 창고코드(WH-BR-…)로 정렬.
    // 강남 1지점 직원 3명(이상철·정민수·한미영)은 동일 창고 WH-BR-001 소속.
    private static final Map<String, UserInfo> FAKE_USERS = Map.of(
            "ADMIN", new UserInfo("ADMIN", "관리자", "ADMIN",          "HQ",     "HQ"),
            "HQ001", new UserInfo("HQ001", "김영희", "HQ_MANAGER",     "HQ",     "HQ"),
            "HQ002", new UserInfo("HQ002", "박철수", "HQ_STAFF",       "HQ",     "HQ"),
            "BR001", new UserInfo("BR001", "이상철", "BRANCH_MANAGER", "BRANCH", "WH-BR-001"),
            "BR002", new UserInfo("BR002", "정민수", "BRANCH_STAFF",   "BRANCH", "WH-BR-001"),
            "BR003", new UserInfo("BR003", "한미영", "BRANCH_STAFF",   "BRANCH", "WH-BR-002")
    );

    @Override
    public Optional<UserInfo> findCurrentUser() {
        // 실 /me는 User 서비스가 토큰을 해석하지만, 목은 전파된 토큰(= 현재 SecurityContext의 JWT)을 직접 읽어
        // preferred_username(사번)으로 가짜 사용자를 찾는다.
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            return Optional.empty();
        }
        String employeeNumber = jwtAuth.getToken().getClaimAsString("preferred_username");
        return Optional.ofNullable(FAKE_USERS.get(employeeNumber));
    }
}
