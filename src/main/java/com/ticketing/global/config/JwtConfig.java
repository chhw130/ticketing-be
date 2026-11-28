package com.ticketing.global.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * JWT 발급기(JwtEncoder)와 검증기(JwtDecoder)를 Bean으로 등록한다. Spring Security 공식 지원(oauth2-resource-server).
 * JwtDecoder Bean이 있으면 Spring의 JWT 필터(BearerTokenAuthenticationFilter)가 요청마다 이걸로 토큰을 검사한다.
 * 프론트로 치면 앱 전체에서 하나만 만들어 쓰는 axios 인스턴스처럼, 한 번 만들어 두고 여러 곳에서 주입받아 쓴다.
 */
@Configuration
public class JwtConfig {

    public static final String TYPE_CLAIM = "type";
    public static final String TYPE_ACCESS = "ACCESS";
    public static final String TYPE_REFRESH = "REFRESH";

    private final SecretKey key;

    // application.yml의 jwt.secret(Base64, 32바이트 이상)을 HS256 서명용 키로 바꾼다
    public JwtConfig(@Value("${jwt.secret}") String secret) {
        this.key = new SecretKeySpec(Base64.getDecoder().decode(secret), "HmacSHA256");
    }

    // 발급기: 로그인할 때 JwtProvider가 토큰을 만드는 데 쓴다
    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    // 검증기: 서명·만료 + "type이 ACCESS인지"를 검사한다 → 리프레시 토큰으로는 API를 못 부른다
    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), // 만료(exp) 검사. 서버 간 시계 차이를 감안해 60초 여유를 둔다
                new JwtClaimValidator<String>(TYPE_CLAIM, TYPE_ACCESS::equals)
        ));
        return decoder;
    }
}
