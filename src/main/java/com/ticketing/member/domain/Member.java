package com.ticketing.member.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 15)
    private String nickname;

    @Column(nullable = false)
    private boolean isBot;

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;

    // 로그인 기능은 아직 없다(2026-12-04 제거). 사람/봇 구분은 isBot으로만 한다
    public Member(String nickname, boolean isBot) {
        this.nickname = nickname;
        this.isBot = isBot;
    }
}
