package com.pkm.salesbackend.infrastructure.user.dto;

public record UserInfo(
        String sub,
        String employeeNumber,
        String name,
        String role,
        String tenancyType,
        String tenancyName
) {}
