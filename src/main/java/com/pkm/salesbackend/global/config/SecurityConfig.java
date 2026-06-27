package com.pkm.salesbackend.global.config;

import com.pkm.salesbackend.global.exception.ProblemDetailAccessDeniedHandler;
import com.pkm.salesbackend.global.exception.ProblemDetailAuthEntryPoint;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JsonMapper jsonMapper, Clock clock) throws Exception {
        // 401/403 포맷 핸들러(에러표준 §11(a)). 여기선 배선만 — 포맷의 단일 진실은 핸들러 클래스가 소유한다.
        AuthenticationEntryPoint authEntryPoint = new ProblemDetailAuthEntryPoint(jsonMapper, clock);
        AccessDeniedHandler accessDeniedHandler = new ProblemDetailAccessDeniedHandler(jsonMapper, clock);
        http
            .csrf(csrf -> csrf.disable())
            // 다운스트림은 무조건 stateless. 세션 만들지 않는다.
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 데이터 보호(R8.3) — 응답 보안 헤더를 명시 적용해 XSS·스니핑·클릭재킹·정보누출 방어를 감사 가능하게 한다.
            //  · HSTS: TLS는 Gateway/ALB에서 종단하므로, server.forward-headers-strategy로 X-Forwarded-Proto를
            //    인식한 보안 요청에만 브라우저가 HTTPS를 강제하도록 한다(평문 로컬에선 미방출 → 개발 무해).
            //  · nosniff: 응답 콘텐츠 타입 추측(JSON을 HTML로 해석한 XSS) 차단.
            //  · frameOptions DENY: iframe 임베드 차단(클릭재킹 방어). API·Swagger 모두 프레이밍 불필요.
            //  · Referrer-Policy: 교차 출처로 URL(식별자 포함) 누출 방지.
            .headers(headers -> headers
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31_536_000))   // 1년
                .contentTypeOptions(Customizer.withDefaults())
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
            .authorizeHttpRequests(auth -> auth
                // §11(b)② ERROR 디스패치 permitAll — STATELESS 리소스 서버에선 /error 재디스패치 때 복원할
                // 인증 컨텍스트가 없어, 이게 없으면 ProblemDetailErrorController(§11(b)①)에 닿기 전 401로 샌다.
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/actuator/health/**").permitAll()
                // Swagger UI·OpenAPI 문서는 토큰 없이 접근(Authorize 버튼으로 토큰을 넣어 호출한다).
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                // Sales는 경로별 role 매핑을 쓰지 않는다 — 인가는 서비스 계층이 소유한다(본사/지점 + 소속 창고 소유권
                // 검증까지 userSub→역할 조회로 판정, ForbiddenRoleException→403 SO_FORBIDDEN). 경로 role 규칙은
                // 그 세분화를 표현 못 하고 이중 소스가 되므로 여기선 인증만 강제한다(에러표준·인가 단일 소스 유지).
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                // §11(a) 401/403을 ProblemDetail로 통일. 기본 BearerToken 핸들러(빈 바디)를 대체.
                .authenticationEntryPoint(authEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
            );
        return http.build();
    }

    /**
     * Keycloak 토큰의 realm_access.roles → Spring 권한으로 변환.
     * Spring 기본 컨버터는 scope만 읽으므로 이 커스텀 컨버터가 필수.
     * 접두사 ROLE_ 자동 부여 → @PreAuthorize("hasRole('ADMIN')") / hasRole(...)로 사용.
     * ⚠️ 전 서비스 동일 컨벤션. 절대 바꾸지 말 것 (ROLE_ 접두사 통일).
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Object realmAccess = jwt.getClaim("realm_access");
            if (!(realmAccess instanceof Map<?, ?> map)) return List.of();
            Object roles = map.get("roles");
            if (!(roles instanceof Collection<?> roleList)) return List.of();
            return roleList.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        });
        return converter;
    }
}
