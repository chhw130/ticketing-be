package com.ticketing.practice.dto;

import com.ticketing.practice.domain.PracticeRound;

import java.time.LocalDateTime;

public record PracticeRoundResponse(
        Long id,
        Long scheduleId, // 원본이 아닌 새로 만든 연습용 회차
        LocalDateTime ticketOpenAt,
        int botCount
) {

    public static PracticeRoundResponse from(PracticeRound round) {
        return new PracticeRoundResponse(
                round.getId(),
                round.getSchedule().getId(),
                round.getSchedule().getTicketOpenAt(),
                round.getBotCount()
        );
    }
}
