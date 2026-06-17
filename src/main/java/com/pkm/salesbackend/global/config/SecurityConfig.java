package com.pkm.salesbackend.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            // 다운스트림은 무조건 stateless. 세션 만들지 않는다.
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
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
