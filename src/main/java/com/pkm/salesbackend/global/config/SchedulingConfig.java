package com.pkm.salesbackend.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * {@code @Scheduled} 활성화 — 멱등 레코드 만료 정리({@code IdempotencyCleanup}) 등 주기 작업 구동.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
