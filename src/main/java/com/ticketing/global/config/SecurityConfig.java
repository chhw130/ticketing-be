package com.ticketing.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 필터 체인 설정. 이 Bean이 있으면 Spring은 기본 설정(전부 로그인 필요, /login 폼) 대신 이걸 쓴다.
 * 프론트로 치면 Next.js middleware에서 경로별로 "통과 / 막기"를 정하는 것과 같다.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())          // 쿠키를 SameSite=Lax로 보내서 다른 사이트의 POST에는 쿠키가 안 실린다
                .formLogin(form -> form.disable())     // Spring 기본 /login 페이지 제거
                .httpBasic(basic -> basic.disable())   // WWW-Authenticate: Basic 응답
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)) // JSESSIONID를 만들지 않는다

                // 경로별 규칙: 위에서부터 검사해서 처음 맞는 규칙이 적용된다 → anyRequest()는 반드시 맨 마지막
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/concerts/**").permitAll()
                        // Swagger: 화면(swagger-ui)과 화면이 불러오는 명세 JSON(api-docs)을 둘 다 열어야 한다
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }
}
