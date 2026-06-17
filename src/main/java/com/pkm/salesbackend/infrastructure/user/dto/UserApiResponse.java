package com.pkm.salesbackend.infrastructure.user.dto;

/**
 * User 서비스 {@code GET /api/users/me}(USER-010) 응답 스키마 — 외부 응답 그대로(인프라 소유).
 *
 * <p>전파된 JWT의 {@code sub}로 User 서비스가 본인을 식별해 돌려준다. Sales가 실제 쓰는 필드만
 * {@link UserInfo}로 매핑하며({@code employeeNumber·name·role·tenancyType·tenancyCode}),
 * {@code id·position·status·createdAt}은 받되 매핑하지 않는다(미사용 — Jackson은 미선언 필드도 무시).
 *
 * <p>⚠️ 실서비스 응답이 USER-010 명세와 다른 지점(필드명은 실서비스 기준으로 맞춤):
 * <ul>
 *   <li>{@code id} — 명세는 long이나 실제 UUID 문자열 → {@code String}.</li>
 *   <li>{@code tenancyCode} — 명세 표엔 {@code tenancyId}로 적혀 있으나 실제 키는 {@code tenancyCode}.
 *       Sales 도메인의 {@code UserInfo.tenancyId}로 매핑한다(값 = 소속코드, 예: WH-BR-001).</li>
 * </ul>
 */
public record UserApiResponse(
        String id,
        String employeeNumber,
        String name,
        String position,
        String role,
        String tenancyType,
        String tenancyCode,
        String status,
        String createdAt
) {}
