package com.pkm.salesbackend.infrastructure.inventory.config;

import com.pkm.salesbackend.infrastructure.common.DownstreamPropagationInterceptor;
import com.pkm.salesbackend.infrastructure.inventory.client.InventoryApiClient;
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
 * Inventory HTTP 클라이언트 등록 — {@code @ImportHttpServices}가 {@link InventoryApiClient}를 프록시 빈으로 자동 등록한다.
 * 통신 컨벤션 v1.2 준수(Item·User 설정과 동일 패턴).
 *
 * <p>{@code @Profile("!mock-inventory")} — mock-inventory 프로파일이 꺼질 때만 활성. mock이 켜진 동안엔
 * 이 설정이 로드되지 않아 {@code inventory.api-url}·실 HTTP 인프라가 필요 없다(local의 Mock 기동 무손상).
 *
 * <p>{@code group = "inventory"} + {@code filterByName("inventory")} — configurer 빈은 전역 수집되어 모든 그룹에
 * 적용되므로, 자기 그룹만 스코프해야 다운스트림(Item·User 등)과 baseUrl이 교차 오염되지 않는다.
 *
 * <p>타임아웃: connect 2s / read 5s — 느린 다운스트림이 내 서비스를 행시키지 않도록(에러표준 §4 → 503).
 * 출고·입고는 상태 변경이지만 멱등키(soNumber)가 있어, 타임아웃 후 같은 키로 재시도해도 이중 반영되지 않는다(규약 §5).
 */
@Configuration
@Profile("!mock-inventory")
@ImportHttpServices(group = "inventory", types = InventoryApiClient.class)
public class InventoryApiConfig {

    @Value("${inventory.api-url}")
    private String baseUrl;

    @Bean
    RestClientHttpServiceGroupConfigurer inventoryHttpConfigurer(DownstreamPropagationInterceptor interceptor) {
        HttpClientSettings settings = HttpClientSettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(2))
                .withReadTimeout(Duration.ofSeconds(5));
        ClientHttpRequestFactory factory = ClientHttpRequestFactoryBuilder.detect().build(settings);

        return groups -> groups.filterByName("inventory")
                .forEachClient((group, builder) ->
                        builder.baseUrl(baseUrl)
                                .requestFactory(factory)
                                .requestInterceptor(interceptor));
    }
}
