package com.ticketing.global.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * 토큰 발급 담당.
 * - 액세스 토큰: JWT. 실제 서명은 Spring의 JwtEncoder가 하고, 여기서는 "무엇을 담을지"만 정한다.
 * 검증은 여기서 하지 않는다 → Spring의 JWT 필터가 JwtDecoder(JwtConfig)로 한다.
 */
@Component
public class JwtProvider {

    private final JwtEncoder jwtEncoder;
    private final Duration accessValidity;
    private final Duration refreshValidity;

    public JwtProvider(JwtEncoder jwtEncoder,
                       @Value("${jwt.access-token-validity}") Duration accessValidity,     // "30m" → Duration 자동 변환
                       @Value("${jwt.refresh-token-validity}") Duration refreshValidity) { // "6h"
        this.jwtEncoder = jwtEncoder;
        this.accessValidity = accessValidity;
        this.refreshValidity = refreshValidity;
    }

    public String createAccessToken(Long memberId) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(memberId)) // sub: 누구의 토큰인가 (문자열만 받는다)
                .issuedAt(now)
                .expiresAt(now.plus(accessValidity))
                .build();

        // 알고리즘을 꼭 적어야 한다. 안 적으면 기본값 RS256(공개키 방식)으로 서명하려다 실패한다
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    // UUID v4는 내부적으로 SecureRandom을 써서 추측할 수 없다. 만료 시각은 DB의 expireAt으로 관리한다
    public String createRefreshToken() {
        return UUID.randomUUID().toString();
    }

    // 쿠키 maxAge(와 리프레시 토큰의 DB expireAt)를 토큰 수명과 맞추는 데 쓴다 → 토큰이 만료되면 브라우저도 쿠키를 버린다
    public Duration getAccessValidity() {
        return accessValidity;
    }

    public Duration getRefreshValidity() {
        return refreshValidity;
    }
}
