package com.ticketing.global.security;

import com.ticketing.global.config.JwtConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Spring을 띄우지 않고 JwtConfig·JwtProvider를 직접 new해서 테스트한다 (DB도 필요 없다).
 */
class JwtProviderTest {

    // 테스트용 키 (32바이트를 Base64로). 실제 키와 달라도 된다
    private static final String SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtMzItYnl0ZXMhIQ==";

    private final JwtConfig jwtConfig = new JwtConfig(SECRET);
    private final JwtDecoder jwtDecoder = jwtConfig.jwtDecoder();
    private final JwtProvider jwtProvider =
            new JwtProvider(jwtConfig.jwtEncoder(), Duration.ofMinutes(30), Duration.ofHours(6));

    @Test
    void 만든_액세스_토큰에서_회원_id를_다시_꺼낸다() {
        String token = jwtProvider.createAccessToken(17L);

        assertThat(jwtDecoder.decode(token).getSubject()).isEqualTo("17");
    }

    @Test
    void 리프레시_토큰은_JWT가_아니라서_액세스_토큰_자리에_쓰면_실패한다() {
        String refreshToken = jwtProvider.createRefreshToken();

        assertThatThrownBy(() -> jwtDecoder.decode(refreshToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void 리프레시_토큰은_매번_다른_값이다() {
        assertThat(jwtProvider.createRefreshToken()).isNotEqualTo(jwtProvider.createRefreshToken());
    }

    @Test
    void 만료된_토큰은_실패한다() {
        // JwtProvider는 "지금" 기준으로만 만들 수 있어서, 10분 전에 발급돼 5분 전에 만료된 토큰을 직접 만든다
        // (유효시간을 음수로 주면 JwtClaimsSet이 거부한다. 기본 검증기는 60초 여유를 두므로 그보다 더 지난 시각으로)
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("17")
                .issuedAt(now.minus(Duration.ofMinutes(10)))
                .expiresAt(now.minus(Duration.ofMinutes(5)))
                .build();
        String token = jwtConfig.jwtEncoder()
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void 다른_키로_서명한_토큰은_실패한다() {
        // 다른 서버(다른 비밀키)가 만든 토큰 = 위조 토큰
        JwtConfig otherConfig = new JwtConfig("b3RoZXItc2VjcmV0LWtleS1mb3Itand0LTMyLWJ5dGVzISE=");
        JwtProvider otherProvider = new JwtProvider(otherConfig.jwtEncoder(), Duration.ofMinutes(30), Duration.ofHours(6));
        String forged = otherProvider.createAccessToken(1L);

        assertThatThrownBy(() -> jwtDecoder.decode(forged))
                .isInstanceOf(JwtException.class);
    }
}
