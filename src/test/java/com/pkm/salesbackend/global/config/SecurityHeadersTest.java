package com.pkm.salesbackend.global.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

/**
 * 데이터 보호(R8.3) — SecurityConfig가 적용한 응답 보안 헤더가 실제로 방출되는지 검증한다.
 * 보안 헤더는 라우팅 이전 필터 체인(HeaderWriterFilter)에서 모든 응답에 적용되므로, 임의 경로의 응답으로 확인한다.
 *
 * <ul>
 *   <li>nosniff·frameOptions DENY·Referrer-Policy: 스니핑·클릭재킹·Referrer 누출 방어 — 항상 방출</li>
 *   <li>HSTS: TLS 종단(X-Forwarded-Proto 반영)으로 인식된 HTTPS 요청에만 방출(평문 요청엔 미방출)</li>
 * </ul>
 */
@WebMvcTest(controllers = SecurityHeadersTest.Probe.class)
@Import({SecurityConfig.class, SecurityHeadersTest.TestBeans.class})
class SecurityHeadersTest {

    @org.springframework.web.bind.annotation.RestController
    static class Probe {
        @org.springframework.web.bind.annotation.GetMapping("/__any")
        String ok() {
            return "ok";
        }
    }

    static class TestBeans {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    // oauth2ResourceServer.jwt() 필터 체인 빌드에 필요한 디코더 + SecurityConfig 파라미터(JsonMapper) 충족용 목.
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    JsonMapper jsonMapper;

    @Autowired
    MockMvc mvc;

    @Test
    @WithMockUser
    void emitsBaselineSecurityHeaders() throws Exception {
        mvc.perform(get("/__any"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "same-origin"));
    }

    @Test
    @WithMockUser
    void emitsHstsOnlyWhenRequestIsHttps() throws Exception {
        // HTTPS로 종단된(프록시가 알려준) 요청 — HSTS 방출.
        mvc.perform(get("/__any").secure(true))
                .andExpect(header().string("Strict-Transport-Security",
                        containsString("max-age=31536000")))
                .andExpect(header().string("Strict-Transport-Security",
                        containsString("includeSubDomains")));

        // 평문(HTTP) 요청 — HSTS 미방출(로컬 개발 무해).
        mvc.perform(get("/__any"))
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
    }
}
