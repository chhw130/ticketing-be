package com.ticketing.practice.repository;

import com.ticketing.concert.domain.SeatGrade;

import java.time.LocalDateTime;

/** 연습 결과 조회용 projection. 예매하지 못한 연습은 좌석·예매 값이 null이다. */
public record PracticeResultRow(
        Long id,
        Long scheduleId,
        Long concertId,
        String concertTitle,
        int botCount,
        LocalDateTime ticketOpenAt,
        Long queueRank,
        LocalDateTime queueEnteredAt,
        SeatGrade seatGrade,
        Integer sectionNo,
        Integer seatNumber,
        Long price,
        LocalDateTime reservedAt,
        Long reservedOrder,
        Long soldCount,
        Long totalSeats
) {
}
