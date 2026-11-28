package com.ticketing.auth.domain;

import com.ticketing.member.domain.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 회원의 리프레시 토큰. 회원당 하나만 둔다 (결정 사항).
 * 재발급할 때 쿠키로 온 토큰이 여기 저장된 값과 같아야 통과한다 → 로그아웃하면 이 행을 지워서 토큰을 진짜로 무효화한다.
 * 4단계에서 Redis로 옮길 예정
 */
@Entity
@Table(indexes = @Index(name = "uk_refresh_token_token", columnList = "token", unique = true))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    @Column(nullable = false, length = 512)
    private String token;

    @Column(nullable = false)
    private LocalDateTime expireAt;

    public RefreshToken(Member member, String token, LocalDateTime expireAt) {
        this.member = member;
        this.token = token;
        this.expireAt = expireAt;
    }

    public void rotate(String newToken, LocalDateTime newExpireAt) {
        this.token = newToken;
        this.expireAt = newExpireAt;
    }
}
