package com.ticketing.reservation.dto;

import com.ticketing.concert.domain.Schedule;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public record ScheduleSectionsResponse(
        Long scheduleId,
        Long concertId,
        LocalDateTime startAt,
        LocalDateTime ticketOpenAt,
        boolean open,
        long millisUntilOpen, // 클라이언트 시계 오차와 무관하게 카운트다운하도록 남은 시간으로 준다. 오픈 후에는 0
        List<SectionStatusResponse> sections
) {

    public static ScheduleSectionsResponse of(Schedule schedule, LocalDateTime now, List<SectionStatusResponse> sections) {
        return new ScheduleSectionsResponse(
                schedule.getId(),
                schedule.getConcert().getId(),
                schedule.getStartAt(),
                schedule.getTicketOpenAt(),
                schedule.isOpen(now),
                Math.max(0, Duration.between(now, schedule.getTicketOpenAt()).toMillis()),
                sections
        );
    }
}
