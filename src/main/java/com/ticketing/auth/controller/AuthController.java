package com.ticketing.auth.controller;

import com.ticketing.auth.dto.LoginRequest;
import com.ticketing.auth.dto.LoginResult;
import com.ticketing.auth.dto.SignUpRequest;
import com.ticketing.auth.dto.TokenResult;
import com.ticketing.auth.service.AuthService;
import com.ticketing.global.common.ApiResult;
import com.ticketing.global.security.JwtProvider;
import com.ticketing.member.dto.MemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@Tag(name = "인증", description = "회원가입, 로그인")
@RestController
@RequestMapping("/api/auth") // 클래스의 공통 주소. 아래 메서드 주소 앞에 붙는다
@RequiredArgsConstructor
public class AuthController {

    public static final String ACCESS_TOKEN_COOKIE = "accessToken";
    public static final String REFRESH_TOKEN_COOKIE = "refreshToken";

    private final AuthService authService;
    private final JwtProvider jwtProvider;

    @Operation(summary = "회원가입")
    @ApiResponse(responseCode = "201", description = "가입 성공")
    @PostMapping("/signup")
    public ResponseEntity<ApiResult<MemberResponse>> signup(@Valid @RequestBody SignUpRequest signUpRequest) {
        MemberResponse member = authService.signup(signUpRequest.loginId(), signUpRequest.password(), signUpRequest.nickname());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResult.of("가입 성공", member));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResult<MemberResponse>> login(@Valid @RequestBody LoginRequest loginRequest) {
        LoginResult loginResult = authService.login(loginRequest.loginId(), loginRequest.password());

        ResponseCookie accessCookie = tokenCookie(ACCESS_TOKEN_COOKIE, loginResult.accessToken(), "/", jwtProvider.getAccessValidity());
        ResponseCookie refreshCookie = tokenCookie(REFRESH_TOKEN_COOKIE, loginResult.refreshToken(), "/api/auth", jwtProvider.getRefreshValidity());

        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, accessCookie.toString())
                .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
                .body(ApiResult.of("로그인 성공", loginResult.member())); // 토큰은 쿠키로만 보낸다
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResult<Void>> rotateRefreshToken(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        TokenResult tokenResult = authService.refresh(refreshToken);

        ResponseCookie newAccessToken = tokenCookie(ACCESS_TOKEN_COOKIE, tokenResult.accessToken(), "/", jwtProvider.getAccessValidity());
        ResponseCookie newRefreshToken = tokenCookie(REFRESH_TOKEN_COOKIE, tokenResult.refreshToken(), "/api/auth", jwtProvider.getRefreshValidity());

        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, newAccessToken.toString())
                .header(HttpHeaders.SET_COOKIE, newRefreshToken.toString())
                .body(ApiResult.of("refresh", null));
    }

    @DeleteMapping("/logout")
    public ResponseEntity<ApiResult<Void>> logout(@CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);

        ResponseCookie newAccessToken = tokenCookie(ACCESS_TOKEN_COOKIE, "", "/", Duration.ZERO);
        ResponseCookie newRefreshToken = tokenCookie(REFRESH_TOKEN_COOKIE, "", "/api/auth", Duration.ZERO);

        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, newAccessToken.toString())
                .header(HttpHeaders.SET_COOKIE, newRefreshToken.toString())
                .body(ApiResult.of("로그아웃", null));
    }

    // 토큰 쿠키 공통 설정. 재발급 API에서도 같은 설정으로 다시 굽게 된다
    private ResponseCookie tokenCookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .sameSite("Lax")
                .secure(true)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
