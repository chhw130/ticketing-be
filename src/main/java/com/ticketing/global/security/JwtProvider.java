package com.ticketing.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;

@Component
public class JwtProvider {

    // 토큰 종류. 페이로드의 "type"에 넣는다.
    public enum TokenType {ACCESS, REFRESH}

    private static final String TYPE_CLAIM = "type";

    private final SecretKey key;
    private final Duration accessValidity;
    private final Duration refreshValidity;

    public JwtProvider(@Value("${jwt.secret}") String secret,
                       @Value("${jwt.access-token-validity}") Duration accessValidity,     // "30m" → Duration 자동 변환
                       @Value("${jwt.refresh-token-validity}") Duration refreshValidity) { // "6h"
        // Base64 문자열 → 서명용 키 객체. 32바이트(256비트)보다 짧으면 여기서 예외가 난다
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessValidity = accessValidity;
        this.refreshValidity = refreshValidity;
    }

    public String createAccessToken(Long memberId) {
        return createToken(memberId, TokenType.ACCESS, accessValidity);
    }

    public String createRefreshToken(Long memberId) {
        return createToken(memberId, TokenType.REFRESH, refreshValidity);
    }

    // 쿠키 maxAge를 토큰 수명과 맞추는 데 쓴다
    public Duration getAccessValidity() {
        return accessValidity;
    }

    public Duration getRefreshValidity() {
        return refreshValidity;
    }

    public Long getMemberId(String token, TokenType expectedType) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token) // 서명과 만료를 여기서 검사한다
                .getPayload();

        String type = claims.get(TYPE_CLAIM, String.class);
        if (!expectedType.name().equals(type)) {
            throw new JwtException("토큰 종류가 다릅니다. expected=" + expectedType + ", actual=" + type);
        }
        return Long.valueOf(claims.getSubject());
    }

    private String createToken(Long memberId, TokenType type, Duration validity) {
        Date now = new Date();
        Date expiresAt = new Date(now.getTime() + validity.toMillis());

        return Jwts.builder()
                .subject(String.valueOf(memberId)) // sub: 누구의 토큰인가 (문자열만 받는다)
                .claim(TYPE_CLAIM, type.name())
                .issuedAt(now)
                .expiration(expiresAt)
                .signWith(key)                     // 키 길이를 보고 HS256을 고른다
                .compact();                        // "xxx.yyy.zzz" 문자열로
    }
}
