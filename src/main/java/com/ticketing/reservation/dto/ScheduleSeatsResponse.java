package com.ticketing.reservation.dto;

import com.ticketing.concert.domain.Schedule;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * GET /api/schedules/{scheduleId}/seats 의 응답. 회차 정보 + 좌석 배치도 전체.
 *
 * 좌석(concert)과 예매(reservation)를 둘 다 써야 하는 응답이라 reservation 패키지에 둔다.
 * concert 쪽에 두면 concert가 reservation을 알게 되어 의존 방향(reservation → concert)이 거꾸로 된다.
 */
public record ScheduleSeatsResponse(
		Long scheduleId,
		Long concertId,
		LocalDateTime startAt,
		LocalDateTime ticketOpenAt,
		boolean open,
		long millisUntilOpen, // 클라이언트 시계 오차와 무관하게 카운트다운하도록 남은 시간으로 준다. 오픈 후에는 0
		List<SeatStatusResponse> seats
) {

	public static ScheduleSeatsResponse of(Schedule schedule, LocalDateTime now, List<SeatStatusResponse> seats) {
		return new ScheduleSeatsResponse(
				schedule.getId(),
				// LAZY 프록시에서 id만 꺼내는 건 추가 쿼리가 나가지 않는다 (FK 값으로 이미 알고 있음)
				schedule.getConcert().getId(),
				schedule.getStartAt(),
				schedule.getTicketOpenAt(),
				schedule.isOpen(now),
				Math.max(0, Duration.between(now, schedule.getTicketOpenAt()).toMillis()),
				seats
		);
	}
}
