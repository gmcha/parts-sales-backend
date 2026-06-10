package com.pkm.salesbackend.infrastructure.user.service;

import com.pkm.salesbackend.domain.so.service.SalesUserClient;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
@Profile("mock-user")
public class MockSalesUserClient implements SalesUserClient {

    // key = JWT sub.
    // 운영에선 sub = Keycloak UUID(employee_number와 다른 값)지만,
    // 로컬 테스트 편의상 employee_number를 sub 값으로 그대로 사용한다.
    // tenancyId = User.tenancy_id. BRANCH 사용자는 tenancyId == Inventory 창고코드(WH-BR-…)로 정렬.
    // 강남 1지점 직원 3명(이상철·정민수·한미영)은 동일 창고 WH-BR-001 소속.
    private static final Map<String, UserInfo> FAKE_USERS = Map.of(
            "ADMIN", new UserInfo("ADMIN", "ADMIN", "관리자", "ADMIN",          "HQ",     "HQ"),
            "HQ001", new UserInfo("HQ001", "HQ001", "김영희", "HQ_MANAGER",     "HQ",     "HQ"),
            "HQ002", new UserInfo("HQ002", "HQ002", "박철수", "HQ_STAFF",       "HQ",     "HQ"),
            "BR001", new UserInfo("BR001", "BR001", "이상철", "BRANCH_MANAGER", "BRANCH", "WH-BR-001"),
            "BR002", new UserInfo("BR002", "BR002", "정민수", "BRANCH_STAFF",   "BRANCH", "WH-BR-001"),
            "BR003", new UserInfo("BR003", "BR003", "한미영", "BRANCH_STAFF",   "BRANCH", "WH-BR-002")
    );

    @Override
    public Optional<UserInfo> findBySub(String sub) {
        return Optional.ofNullable(FAKE_USERS.get(sub));
    }
}
