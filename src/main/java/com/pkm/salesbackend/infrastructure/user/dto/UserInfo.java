package com.pkm.salesbackend.infrastructure.user.dto;

/**
 * Sales 도메인이 User 정보를 받을 때 쓰는 DTO. 외부 응답(UserApiResponse)과 분리하고,
 * Sales가 실제로 쓰는 필드만 담는다(USER-010 /me 응답 중 id·position·status·createdAt은 미사용).
 *
 * <p>필드는 User 테이블/Keycloak 컨벤션과 정합한다:
 * <ul>
 *   <li>{@code employeeNumber} — User.employee_number (HQ001 / BR001 …) = 토큰 preferred_username(사번). 업무 키·감사 _by 출처.</li>
 *   <li>{@code name}       — User.name</li>
 *   <li>{@code role}       — User.role (ADMIN / HQ_MANAGER / HQ_STAFF / BRANCH_MANAGER / BRANCH_STAFF)</li>
 *   <li>{@code tenancyType}— User.tenancy_type (HQ / BRANCH)</li>
 *   <li>{@code tenancyId}  — User.tenancy_id ("HQ" 또는 지점코드). ⚠️ 창고코드(WH-…)와는 별개 개념.</li>
 * </ul>
 *
 * <p>Keycloak {@code sub}(UUID)는 담지 않는다 — /me 응답에 없고 Sales 로직에서도 쓰지 않는다.
 * 신원 식별은 토큰(SecurityContext/전파된 Bearer)이 담당한다(Keycloak 컨벤션 §12: sub는 조인키 전용).
 */
public record UserInfo(
        String employeeNumber,
        String name,
        String role,
        String tenancyType,
        String tenancyId
) {}
