package com.pkm.salesbackend.infrastructure.item.config;

import com.pkm.salesbackend.infrastructure.common.DownstreamPropagationInterceptor;
import com.pkm.salesbackend.infrastructure.item.client.ItemApiClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Item HTTP 클라이언트 등록 — {@code @ImportHttpServices}가 {@link ItemApiClient}를 프록시 빈으로 자동 등록한다.
 *
 * <p>{@code @Profile("!mock-item")} — mock-item 프로파일이 꺼질 때만 활성. mock이 켜진 동안엔
 * 이 설정이 로드되지 않아 {@code item.api-url}·실 HTTP 인프라가 필요 없다(기존 mock 컨텍스트 무손상).
 *
 * <p>타임아웃: connect 2s / read 5s. 느린 다운스트림이 내 서비스를 행시키지 않도록 필수
 * (에러표준 §4 — 진짜 불가용은 503으로 끊는다).
 *
 * <p>참고: 통신 컨벤션은 Boot의 {@code ClientHttpRequestFactoryBuilder}를 쓰지만 현재 classpath에 없어
 * spring-web 네이티브 {@link JdkClientHttpRequestFactory}로 동일 효과를 낸다(의존성 추가 불필요).
 */
@Configuration
@Profile("!mock-item")
@ImportHttpServices(types = ItemApiClient.class)
public class ItemApiConfig {

    @Value("${item.api-url}")
    private String baseUrl;

    @Bean
    RestClientHttpServiceGroupConfigurer itemHttpConfigurer(DownstreamPropagationInterceptor interceptor) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(5));

        return groups -> groups.forEachClient((group, builder) ->
                builder.baseUrl(baseUrl)
                        .requestFactory(factory)
                        .requestInterceptor(interceptor));
    }
}
