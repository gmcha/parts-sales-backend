package com.pkm.salesbackend.infrastructure.user.dto;

/**
 * Sales 도메인이 User 정보를 받을 때 쓰는 DTO. 외부 응답(UserApiResponse)과 분리.
 *
 * <p>필드는 User 테이블/Keycloak 컨벤션과 정합한다:
 * <ul>
 *   <li>{@code sub}        — Keycloak JWT의 sub (UUID). 내부 식별자(Keycloak 컨벤션 §12).
 *                            User 테이블엔 없고 Keycloak이 소유. employee_number와 별개 값.</li>
 *   <li>{@code employeeNumber} — User.employee_number (HQ001 / BR001 …). 업무 키.</li>
 *   <li>{@code name}       — User.name</li>
 *   <li>{@code role}       — User.role (ADMIN / HQ_MANAGER / HQ_STAFF / BRANCH_MANAGER / BRANCH_STAFF)</li>
 *   <li>{@code tenancyType}— User.tenancy_type (HQ / BRANCH)</li>
 *   <li>{@code tenancyId}  — User.tenancy_id ("HQ" 또는 지점코드). ⚠️ 창고코드(WH-…)와는 별개 개념.</li>
 * </ul>
 */
public record UserInfo(
        String sub,
        String employeeNumber,
        String name,
        String role,
        String tenancyType,
        String tenancyId
) {}
