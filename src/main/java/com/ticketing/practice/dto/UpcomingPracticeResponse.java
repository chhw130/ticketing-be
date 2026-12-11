package com.ticketing.practice.dto;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.practice.domain.PracticeRound;

import java.time.Duration;
import java.time.LocalDateTime;

public record UpcomingPracticeResponse(
        Long id,
        String concertTitle,
        LocalDateTime ticketOpenAt,
        long millisUntilOpen, // 클라이언트 시계 오차와 무관하게 카운트다운하도록 남은 시간으로 준다
        int botCount
) {

    public static UpcomingPracticeResponse of(PracticeRound round, LocalDateTime now) {
        Schedule schedule = round.getSchedule();
        return new UpcomingPracticeResponse(
                round.getId(),
                schedule.getConcert().getTitle(),
                schedule.getTicketOpenAt(),
                Duration.between(now, schedule.getTicketOpenAt()).toMillis(),
                round.getBotCount()
        );
    }
}
