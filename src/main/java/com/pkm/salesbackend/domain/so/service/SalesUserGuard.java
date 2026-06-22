package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.domain.so.exception.ForbiddenRoleException;
import com.pkm.salesbackend.domain.so.exception.UserNotFoundException;
import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Sales 도메인의 현재 사용자 해소 + 역할/소속 검증을 한곳에 모은 가드.
 *
 * <p>역할 검사는 모두 <b>null-safe</b>다 — 외부 User 응답(UserApiResponse)에 nullability 계약이 없어
 * {@code role}/{@code tenancyId}가 null로 전파될 수 있고, {@code Set.of(...).contains(null)}은 NPE(→500)를
 * 던지기 때문이다. 결함 있는 외부 데이터는 5xx가 아니라 4xx(403/404)로 fail-fast 한다.
 *
 * <p>발주(SO)·대시보드 등 지점/본사 권한을 쓰는 모든 서비스가 이 가드를 재사용해 동일하게 동작한다.
 */
@Component
@RequiredArgsConstructor
public class SalesUserGuard {

    // 지점 사용자 — 발주 등록/수정/삭제·입고·지점 대시보드.
    public static final Set<String> BRANCH_ROLES = Set.of("BRANCH_STAFF", "BRANCH_MANAGER");
    // 본사 사용자 — 전체 조회·본사 대시보드.
    public static final Set<String> HQ_ROLES = Set.of("ADMIN", "HQ_MANAGER", "HQ_STAFF");
    // 본사 의사결정(승인/거절) — REQUESTED를 SHIPPED 또는 REJECTED로 전이.
    public static final Set<String> HQ_DECISION_ROLES = Set.of("ADMIN", "HQ_MANAGER");

    private final SalesUserClient salesUserClient;

    /** 현재 인증 사용자 — 대응하는 User 레코드가 없으면 404(USER_NOT_FOUND). */
    public UserInfo currentUser() {
        return salesUserClient.findCurrentUser().orElseThrow(UserNotFoundException::new);
    }

    // ── null-safe 역할 판정 ─────────────────────────────────────
    public boolean isHq(UserInfo user) {
        return user.role() != null && HQ_ROLES.contains(user.role());
    }

    public boolean isBranch(UserInfo user) {
        return user.role() != null && BRANCH_ROLES.contains(user.role());
    }

    // ── 역할 요구(불충족 시 403) ────────────────────────────────
    /** 단일 역할 요구. requiredRole이 non-null이라 {@code equals}로 null-safe하다. */
    public void requireRole(UserInfo user, String requiredRole, String message) {
        if (!requiredRole.equals(user.role())) {
            throw new ForbiddenRoleException(message);
        }
    }

    public void requireAnyRole(UserInfo user, Set<String> allowedRoles, String message) {
        if (user.role() == null || !allowedRoles.contains(user.role())) {
            throw new ForbiddenRoleException(message);
        }
    }

    public void requireHq(UserInfo user, String message) {
        requireAnyRole(user, HQ_ROLES, message);
    }

    public void requireDecision(UserInfo user, String message) {
        requireAnyRole(user, HQ_DECISION_ROLES, message);
    }

    public void requireBranch(UserInfo user, String message) {
        requireAnyRole(user, BRANCH_ROLES, message);
    }

    // ── 복합 헬퍼 ──────────────────────────────────────────────
    /** 현재 사용자를 조회하고 지점 사용자 권한을 검증해 반환한다. */
    public UserInfo requireBranchUser(String message) {
        UserInfo user = currentUser();
        requireBranch(user, message);
        return user;
    }

    /**
     * 지점 사용자의 소속 창고코드(tenancyId)를 반환한다.
     * null/blank면 4xx로 차단 — 소속 없는 사용자의 요청이 쿼리로 새어 "빈 결과"로 위장되지 않게 한다.
     */
    public String requireBranchWarehouse(UserInfo user, String message) {
        String code = user.tenancyId();
        if (code == null || code.isBlank()) {
            throw new ForbiddenRoleException(message);
        }
        return code;
    }
}
