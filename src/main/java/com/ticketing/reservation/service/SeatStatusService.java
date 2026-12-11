package com.ticketing.reservation.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.domain.Seat;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.reservation.dto.ScheduleSeatsResponse;
import com.ticketing.reservation.dto.ScheduleSectionsResponse;
import com.ticketing.reservation.dto.SeatDisplayStatus;
import com.ticketing.reservation.dto.SeatStatusResponse;
import com.ticketing.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SeatStatusService {

	private final ScheduleRepository scheduleRepository;
	private final SeatRepository seatRepository;
	private final ReservationRepository reservationRepository;
	private final SeatHoldService seatHoldService;

	public ScheduleSeatsResponse findSeats(Long scheduleId) {
		return findSeats(scheduleId, LocalDateTime.now());
	}

	public ScheduleSeatsResponse findSeats(Long scheduleId, LocalDateTime now) {
		Schedule schedule = getSchedule(scheduleId);
		List<Seat> seats = seatRepository.findByScheduleIdOrderBySeatNumberAsc(scheduleId);
		return toResponse(schedule, now, seats, reservationRepository.findSoldSeatIds(scheduleId));
	}

	public ScheduleSeatsResponse findSectionSeats(Long scheduleId, int sectionNo) {
		Schedule schedule = getSchedule(scheduleId);
		List<Seat> seats = seatRepository.findByScheduleIdAndSectionNoOrderBySeatNumberAsc(scheduleId, sectionNo);
		return toResponse(schedule, LocalDateTime.now(), seats,
				reservationRepository.findSoldSeatIds(scheduleId, sectionNo));
	}

	public ScheduleSectionsResponse findSections(Long scheduleId) {
		Schedule schedule = getSchedule(scheduleId);
		return ScheduleSectionsResponse.of(
				schedule, LocalDateTime.now(), reservationRepository.findSectionStatuses(scheduleId));
	}

	public boolean isSoldOut(Long scheduleId) {
		return findFirstAvailable(scheduleId, 1).isEmpty();
	}

	/** 임의의 좌석 번호부터 훑어 처음 만나는 빈 좌석을 고른다. 전체 빈 좌석을 읽지 않기 위해서다. */
	public Optional<Long> findRandomAvailableSeatId(Long scheduleId) {
		int seatCount = seatRepository.countByScheduleId(scheduleId);
		if (seatCount == 0) return Optional.empty();

		int fromNumber = ThreadLocalRandom.current().nextInt(seatCount) + 1;
		return findFirstAvailable(scheduleId, fromNumber)
				.or(() -> findFirstAvailable(scheduleId, 1));
	}

	private Optional<Long> findFirstAvailable(Long scheduleId, int fromNumber) {
		return reservationRepository.findAvailableSeatIds(scheduleId, fromNumber, Limit.of(1)).stream().findFirst();
	}

	private Schedule getSchedule(Long scheduleId) {
		return scheduleRepository.findById(scheduleId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND, "id=" + scheduleId));
	}

	private ScheduleSeatsResponse toResponse(
			Schedule schedule, LocalDateTime now, List<Seat> seats, Set<Long> soldSeatIds) {
		Set<Long> heldSeatIds = seatHoldService.findHeldSeatIds(seats.stream().map(Seat::getId).toList());
		List<SeatStatusResponse> seatResponses = seats.stream()
				.map(seat -> SeatStatusResponse.of(seat, toStatus(seat.getId(), soldSeatIds, heldSeatIds)))
				.toList();
		return ScheduleSeatsResponse.of(schedule, now, seatResponses);
	}

	private SeatDisplayStatus toStatus(Long seatId, Set<Long> soldSeatIds, Set<Long> heldSeatIds) {
		if (soldSeatIds.contains(seatId)) return SeatDisplayStatus.SOLD;
		return heldSeatIds.contains(seatId) ? SeatDisplayStatus.HELD : SeatDisplayStatus.AVAILABLE;
	}
}
