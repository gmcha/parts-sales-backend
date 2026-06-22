package com.pkm.salesbackend.infrastructure.activity.config;

import com.pkm.salesbackend.infrastructure.activity.client.ActivityApiClient;
import com.pkm.salesbackend.infrastructure.common.DownstreamPropagationInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

import java.time.Duration;

/**
 * 작업 이력 HTTP 클라이언트 등록 — {@code @ImportHttpServices}가 {@link ActivityApiClient}를 프록시 빈으로 등록한다.
 * 통신 컨벤션 v1.2 준수(User/Item 설정과 동일 패턴).
 *
 * <p>baseUrl은 {@code activity.api-url}을 따로 두지 않고 {@code user.api-url}을 재사용한다 — 작업 이력 API는
 * userbackend(8081)에 함께 살기 때문(설계서: 이력 테이블 소유자 = userbackend). 호스트/포트가 동일해 중복 설정을 피한다.
 *
 * <p>{@code @Profile("!mock-activity")} — User 그룹과 별개 프로파일로 둬, mock-user를 켜도 작업 이력은 실연동을
 * 유지하는 등 독립적으로 토글된다. {@code group = "activity"} + {@code filterByName("activity")}로 configurer를
 * 자기 그룹에만 스코프해 다른 다운스트림과 baseUrl 교차 오염을 막는다.
 *
 * <p>타임아웃: connect 2s / read 5s(User/Item과 동일).
 */
@Configuration
@Profile("!mock-activity")
@ImportHttpServices(group = "activity", types = ActivityApiClient.class)
public class ActivityApiConfig {

    // 작업 이력 API는 userbackend에 함께 산다 → user.api-url 재사용(별도 activity.api-url 없음).
    @Value("${user.api-url}")
    private String baseUrl;

    @Bean
    RestClientHttpServiceGroupConfigurer activityHttpConfigurer(DownstreamPropagationInterceptor interceptor) {
        HttpClientSettings settings = HttpClientSettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(2))
                .withReadTimeout(Duration.ofSeconds(5));
        ClientHttpRequestFactory factory = ClientHttpRequestFactoryBuilder.detect().build(settings);

        return groups -> groups.filterByName("activity")
                .forEachClient((group, builder) ->
                        builder.baseUrl(baseUrl)
                                .requestFactory(factory)
                                .requestInterceptor(interceptor));
    }
}
