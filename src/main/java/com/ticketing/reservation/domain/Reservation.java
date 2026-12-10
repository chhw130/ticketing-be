package com.ticketing.reservation.domain;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.domain.Seat;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(
        uniqueConstraints = @UniqueConstraint(
                name = "uk_reservation_active_seat",
                columnNames = "active_seat_id"
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", nullable = false)
    private Schedule schedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_id", nullable = false)
    private Seat seat;

    // 중복 예매를 막는 UNIQUE용 컬럼. 유효한 예매면 좌석 id, 취소되면 null.
    // seat_id에 바로 UNIQUE를 걸면 취소한 좌석을 다시 팔 수 없다. MySQL의 UNIQUE는 null끼리는 중복으로 보지 않는다
    // (좌석이 회차마다 따로 있어서 좌석 id만으로 "회차 + 좌석"이 정해진다)
    @Column(name = "active_seat_id")
    private Long activeSeatId;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ReserveStatus status;

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;

    public Reservation(Member member, Seat seat, Schedule schedule) {
        this.member = member;
        this.seat = seat;
        this.activeSeatId = seat.getId();
        this.schedule = schedule;
        this.status = ReserveStatus.CONFIRMED;
    }

    // 현재 entity관련 로직만 의존하고 있어 service layer에는 두지 않음.
    public void cancel() {
        if (this.status == ReserveStatus.CANCELED) {
            throw new BusinessException(ErrorCode.RESERVATION_ALREADY_CANCELED, "id=" + id);
        }
        this.status = ReserveStatus.CANCELED;
        this.activeSeatId = null; // 좌석을 놓아줘서 다시 예매할 수 있게 한다
    }

}
