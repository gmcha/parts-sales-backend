package com.pkm.salesbackend.infrastructure.item.config;

import com.pkm.salesbackend.infrastructure.common.DownstreamPropagationInterceptor;
import com.pkm.salesbackend.infrastructure.item.client.ItemApiClient;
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
 * Item HTTP 클라이언트 등록 — {@code @ImportHttpServices}가 {@link ItemApiClient}를 프록시 빈으로 자동 등록한다.
 * 통신 컨벤션 v1.2 준수.
 *
 * <p>{@code @Profile("!mock-item")} — mock-item 프로파일이 꺼질 때만 활성. mock이 켜진 동안엔
 * 이 설정이 로드되지 않아 {@code item.api-url}·실 HTTP 인프라가 필요 없다(기존 mock 컨텍스트 무손상).
 *
 * <p>{@code group = "item"} + {@code filterByName("item")} — configurer 빈은 전역 수집되어 모든 그룹에
 * 적용되므로, 자기 그룹만 스코프해야 다운스트림(Inventory·User 등)이 늘어도 baseUrl이 교차 오염되지 않는다.
 *
 * <p>타임아웃: connect 2s / read 5s. 느린 다운스트림이 내 서비스를 행시키지 않도록 필수
 * (에러표준 §4 — 진짜 불가용은 503으로 끊는다).
 */
@Configuration
@Profile("!mock-item")
@ImportHttpServices(group = "item", types = ItemApiClient.class)
public class ItemApiConfig {

    @Value("${item.api-url}")
    private String baseUrl;

    @Bean
    RestClientHttpServiceGroupConfigurer itemHttpConfigurer(DownstreamPropagationInterceptor interceptor) {
        HttpClientSettings settings = HttpClientSettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(2))
                .withReadTimeout(Duration.ofSeconds(5));
        ClientHttpRequestFactory factory = ClientHttpRequestFactoryBuilder.detect().build(settings);

        return groups -> groups.filterByName("item")
                .forEachClient((group, builder) ->
                        builder.baseUrl(baseUrl)
                                .requestFactory(factory)
                                .requestInterceptor(interceptor));
    }
}
