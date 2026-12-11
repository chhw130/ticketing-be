package com.ticketing.reservation.dto;

import com.ticketing.concert.domain.Seat;
import com.ticketing.concert.domain.SeatGrade;

public record SeatHoldResponse(
        Long seatId,
        int sectionNo,
        Integer seatNumber,
        SeatGrade grade,
        Long price,
        long remainingMs
) {

    public static SeatHoldResponse of(Seat seat, long remainingMs) {
        return new SeatHoldResponse(
                seat.getId(), seat.getSectionNo(), seat.getSeatNumber(), seat.getSeatGrade(), seat.getPrice(), remainingMs);
    }
}
