package com.ticketing.concert.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(
        uniqueConstraints = @UniqueConstraint(
                name = "uk_seat_schedule_seat_number",
                columnNames = {"schedule_id", "seat_number"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", nullable = false)
    private Schedule schedule;

    @Column(nullable = false)
    private int sectionNo;

    @Column(nullable = false)
    private Integer seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SeatGrade seatGrade;

    @Column(nullable = false)
    private Long price;

    public Seat(Schedule schedule, Integer seatNumber, SeatGrade seatGrade, Long price) {
        this(schedule, 1, seatNumber, seatGrade, price);
    }

    public Seat(Schedule schedule, int sectionNo, Integer seatNumber, SeatGrade seatGrade, Long price) {
        this.schedule = schedule;
        this.sectionNo = sectionNo;
        this.seatNumber = seatNumber;
        this.seatGrade = seatGrade;
        this.price = price;
    }

}
