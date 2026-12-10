package com.ticketing.practice.domain;

import com.ticketing.concert.domain.Schedule;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 연습 한 판. 연습마다 전용 회차를 새로 만들어 연결하며, 오픈 시각은 {@link Schedule#getTicketOpenAt()}을 따른다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PracticeRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
