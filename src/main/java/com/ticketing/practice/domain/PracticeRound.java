package com.ticketing.practice.domain;

import com.ticketing.concert.domain.Schedule;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 연습 한 판. 시작할 때마다 새 회차(빈 좌석)를 만들어 연결한다.
 * 오픈 시각은 회차의 ticketOpenAt에 있어서 여기에 또 저장하지 않는다 (같은 값을 두 곳에 두면 어긋날 수 있다)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PracticeRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 연습 한 판에 회차 하나 (1:1). @OneToOne은 schedule_id에 UNIQUE도 걸어 준다
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", nullable = false)
    private Schedule schedule;

    @Column(nullable = false)
    private int botCount;

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;

    public PracticeRound(Schedule schedule, int botCount) {
        this.schedule = schedule;
        this.botCount = botCount;
    }
}
