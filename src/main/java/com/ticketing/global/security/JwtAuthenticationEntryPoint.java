package com.ticketing.global.security;

import com.ticketing.global.error.ErrorCode;
import com.ticketing.global.error.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 로그인이 필요한 경로에 인증 없이(토큰 없음·만료·위조) 들어왔을 때 응답을 만드는 곳.
 *
 * 왜 GlobalExceptionHandler로 처리하지 않나: 인증 실패는 필터 단계에서 일어나 Controller까지 가지 않는다.
 * @RestControllerAdvice는 Controller 안에서 난 예외만 잡으므로, 여기서 직접 JSON을 써 줘야 한다.
 * 응답 모양은 다른 에러와 같은 ErrorResponse로 맞춘다 → 프론트는 code가 UNAUTHORIZED면 재발급을 시도하면 된다.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    // Spring Boot 4는 Jackson 3(tools.jackson)을 쓴다. Controller가 응답을 JSON으로 바꿀 때 쓰는 것과 같은 Bean
    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ErrorCode errorCode = ErrorCode.UNAUTHORIZED;

        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name()); // 안 하면 한글 메시지가 깨진다
        objectMapper.writeValue(response.getWriter(), ErrorResponse.of(errorCode));
    }
}
