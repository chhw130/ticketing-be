package com.ticketing.global.config;

import com.ticketing.global.security.JwtAuthenticationEntryPoint;
import jakarta.servlet.http.Cookie;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

import java.util.Arrays;

/**
 * Spring Security 필터 체인 설정. 이 Bean이 있으면 Spring은 기본 설정(전부 로그인 필요, /login 폼) 대신 이걸 쓴다.
 */
@Configuration
public class SecurityConfig {

    // AuthController가 굽는 쿠키 이름과 같아야 한다
    private static final String ACCESS_TOKEN_COOKIE = "accessToken";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationEntryPoint authenticationEntryPoint) throws Exception {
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
                        .anyRequest().authenticated())

                // JWT 인증 (Spring 공식 지원). Spring의 JWT 필터가 요청마다:
                //   1. bearerTokenResolver로 토큰을 꺼내고 (없으면 익명으로 통과 → 경로 규칙이 막을지 정한다)
                //   2. JwtDecoder Bean(JwtConfig)으로 서명·만료·type을 검사해서
                //   3. 통과하면 "회원 N번"으로 SecurityContext에 등록, 실패하면 entryPoint로 401
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .bearerTokenResolver(cookieTokenResolver())
                        .authenticationEntryPoint(authenticationEntryPoint)) // 토큰이 잘못됐을 때

                // 토큰 없이 로그인 필요 경로에 왔을 때도 같은 401 + ErrorResponse JSON
                .exceptionHandling(e -> e.authenticationEntryPoint(authenticationEntryPoint));
        return http.build();
    }

    // 기본은 Authorization: Bearer 헤더에서 읽는다. 우리는 HttpOnly 쿠키로 주고받으므로 쿠키에서 읽게 바꾼다
    private BearerTokenResolver cookieTokenResolver() {
        return request -> {
            Cookie[] cookies = request.getCookies(); // 쿠키가 하나도 없으면 빈 배열이 아니라 null
            if (cookies == null) {
                return null;
            }
            return Arrays.stream(cookies)
                    .filter(c -> ACCESS_TOKEN_COOKIE.equals(c.getName()))
                    .map(Cookie::getValue)
                    .filter(value -> !value.isBlank()) // 빈 값(accessToken=)은 토큰 없음으로 본다
                    .findFirst()
                    .orElse(null);
        };
    }
}
