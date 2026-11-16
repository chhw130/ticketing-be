package com.ticketing.global.security;

import com.ticketing.global.security.JwtProvider.TokenType;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Spring을 띄우지 않고 JwtProvider를 직접 new해서 테스트한다 (DB도 필요 없다).
 * 프론트로 치면 컴포넌트 렌더링 없이 순수 함수만 테스트하는 것.
 */
class JwtProviderTest {

	// 테스트용 키 (32바이트를 Base64로). 실제 키와 달라도 된다
	private static final String SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtMzItYnl0ZXMhIQ==";

	private final JwtProvider jwtProvider =
			new JwtProvider(SECRET, Duration.ofMinutes(30), Duration.ofHours(6));

	@Test
	void 만든_액세스_토큰에서_회원_id를_다시_꺼낸다() {
		String token = jwtProvider.createAccessToken(17L);

		assertThat(jwtProvider.getMemberId(token, TokenType.ACCESS)).isEqualTo(17L);
	}

	@Test
	void 리프레시_토큰을_액세스_토큰_자리에_쓰면_실패한다() {
		String refreshToken = jwtProvider.createRefreshToken(17L);

		assertThatThrownBy(() -> jwtProvider.getMemberId(refreshToken, TokenType.ACCESS))
				.isInstanceOf(JwtException.class);
	}

	@Test
	void 만료된_토큰은_실패한다() {
		// 유효시간을 음수로 줘서 만들자마자 만료된 토큰을 만든다
		JwtProvider expiredProvider = new JwtProvider(SECRET, Duration.ofSeconds(-1), Duration.ofHours(6));
		String token = expiredProvider.createAccessToken(17L);

		assertThatThrownBy(() -> jwtProvider.getMemberId(token, TokenType.ACCESS))
				.isInstanceOf(ExpiredJwtException.class);
	}

	@Test
	void 다른_키로_서명한_토큰은_실패한다() {
		// 다른 서버(다른 비밀키)가 만든 토큰 = 위조 토큰
		JwtProvider otherProvider = new JwtProvider(
				"b3RoZXItc2VjcmV0LWtleS1mb3Itand0LTMyLWJ5dGVzISE=", Duration.ofMinutes(30), Duration.ofHours(6));
		String forged = otherProvider.createAccessToken(1L);

		assertThatThrownBy(() -> jwtProvider.getMemberId(forged, TokenType.ACCESS))
				.isInstanceOf(JwtException.class);
	}
}
