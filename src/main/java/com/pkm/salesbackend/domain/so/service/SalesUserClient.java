package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;

import java.util.Optional;

public interface SalesUserClient {

    /**
     * 현재 인증된 사용자 정보를 조회한다 — User 서비스의 {@code GET /api/users/me}(USER-010) 대응.
     *
     * <p>신원은 <b>토큰에서</b> 결정한다(Keycloak 컨벤션 §9·§12): 전파된 JWT를 User 서비스가 자체 검증·해석해
     * 본인 레코드를 돌려준다. 호출자가 sub/사번 같은 식별자를 넘기지 않는다(예전 {@code findBySub(sub)}를 대체).
     *
     * <p>인증 사용자에 대응하는 User 레코드가 없으면 {@link Optional#empty()}(→ 404 USER_NOT_FOUND).
     */
    Optional<UserInfo> findCurrentUser();
}
