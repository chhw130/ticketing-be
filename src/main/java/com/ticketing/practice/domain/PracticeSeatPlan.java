package com.ticketing.practice.domain;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.domain.Seat;
import com.ticketing.concert.domain.SeatGrade;

import java.util.ArrayList;
import java.util.List;

/** 연습 회차의 좌석 배치. 구역 20개 × 100석 = 2,000석. 좌석 번호는 회차 전체에서 이어진다. */
public final class PracticeSeatPlan {

    private static final int SEATS_PER_SECTION = 100;

    private static final List<Block> BLOCKS = List.of(
            new Block(SeatGrade.VIP, 2, 150_000L),
            new Block(SeatGrade.S, 5, 120_000L),
            new Block(SeatGrade.A, 6, 90_000L),
            new Block(SeatGrade.B, 7, 60_000L)
    );

    private record Block(SeatGrade grade, int sections, Long price) {
    }

    private PracticeSeatPlan() {
    }

    public static List<Seat> createSeats(Schedule schedule) {
        List<Seat> seats = new ArrayList<>();
        int section = 0;
        for (Block block : BLOCKS) {
            for (int i = 0; i < block.sections(); i++) {
                section++;
                for (int j = 0; j < SEATS_PER_SECTION; j++) {
                    seats.add(new Seat(schedule, section, seats.size() + 1, block.grade(), block.price()));
                }
            }
        }
        return seats;
    }
}
