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

    // key = JWT sub (로컬 테스트용으로 employee_number를 sub으로 사용)
    private static final Map<String, UserInfo> FAKE_USERS = Map.of(
            "ADMIN", new UserInfo("ADMIN", "ADMIN", "관리자",  "ADMIN",          "HQ",     "본사"),
            "HQ001", new UserInfo("HQ001", "HQ001", "김영희",  "HQ_MANAGER",     "HQ",     "본사"),
            "HQ002", new UserInfo("HQ002", "HQ002", "박철수",  "HQ_STAFF",       "HQ",     "본사"),
            "BR001", new UserInfo("BR001", "BR001", "이상철",  "BRANCH_MANAGER", "BRANCH", "강남 1지점"),
            "BR002", new UserInfo("BR002", "BR002", "정민수",  "BRANCH_STAFF",   "BRANCH", "강남 1지점"),
            "BR003", new UserInfo("BR003", "BR003", "한미영",  "BRANCH_STAFF",   "BRANCH", "강남 1지점")
    );

    @Override
    public Optional<UserInfo> findBySub(String sub) {
        return Optional.ofNullable(FAKE_USERS.get(sub));
    }
}
