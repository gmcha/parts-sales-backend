package com.pkm.salesbackend.domain.so.service;

import com.pkm.salesbackend.infrastructure.user.dto.UserInfo;

import java.util.Optional;

public interface SalesUserClient {
    Optional<UserInfo> findBySub(String sub);
}
