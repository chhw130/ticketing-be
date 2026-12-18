package com.ticketing.reservation.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueService;
import com.ticketing.reservation.domain.ReserveStatus;
import com.ticketing.reservation.dto.SeatHoldResponse;
import com.ticketing.reservation.repository.ReservationRepository;
import com.ticketing.reservation.repository.SeatHoldStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 입장 확인 → 좌석 선점 → 예매 확정 → 자리 반납. 대기열을 쓰지 않는 회차는 입장 확인 없이 진행한다.
 * {@link ReservationWriter#save}는 좌석 락이 트랜잭션의 첫 조회여야 하므로, 여기에는 @Transactional을 붙이지 않는다.
 */
@Service
@RequiredArgsConstructor
public class TicketingService {

    private final ScheduleRepository scheduleRepository;
    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;
    private final QueueService queueService;
    private final SeatHoldStore seatHoldStore;
    private final ReservationWriter reservationWriter;

    public SeatHoldResponse hold(Participant participant, Long seatId) {
        Schedule schedule = getScheduleOf(seatId);
        if (!schedule.isOpen(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.TICKET_NOT_OPEN);
        }

        checkAdmitted(schedule, participant);

        boolean isHold = seatHoldStore.hold(schedule.getId(), seatId, participant);
        if (!isHold) {
            throw new BusinessException(ErrorCode.SEAT_ALREADY_HELD, "seatId=" + seatId);
        }
        // 예매가 끝나야 선점이 풀리므로, 선점한 뒤에 확인해야 방금 팔린 좌석을 놓치지 않는다
        boolean isReserved = reservationRepository.existsBySeatIdAndStatusNot(seatId, ReserveStatus.CANCELED);

        if (isReserved) {
            seatHoldStore.release(schedule.getId(), seatId, participant);
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED, "seatId=" + seatId);
        }
        return findHold(schedule.getId(), participant)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEAT_HOLD_EXPIRED));
    }

    public Optional<SeatHoldResponse> findHold(Long scheduleId, Participant participant) {
        return seatHoldStore.findHeldSeatId(scheduleId, participant)
                .filter(seatId -> seatHoldStore.isHeldBy(seatId, participant))
                .flatMap(seatRepository::findById)
                .map(seat -> SeatHoldResponse.of(seat, seatHoldStore.getRemainingMs(seat.getId())));
    }

    /**
     * 선점을 취소하고 다시 고를 수 있게 한다.
     */
    public void releaseHold(Participant participant, Long seatId) {
        seatHoldStore.release(getScheduleOf(seatId).getId(), seatId, participant);
    }

    public Long reserve(Participant participant, Long memberId, Long seatId) {
        Schedule schedule = getScheduleOf(seatId);
        checkAdmitted(schedule, participant);
        if (!seatHoldStore.isHeldBy(seatId, participant)) {
            throw new BusinessException(ErrorCode.SEAT_HOLD_EXPIRED);
        }

        Long reservationId = reservationWriter.save(memberId, seatId);
        seatHoldStore.release(schedule.getId(), seatId, participant);
        if (schedule.isPractice()) queueService.leave(schedule.getId(), participant);
        return reservationId;
    }

    private Schedule getScheduleOf(Long seatId) {
        return scheduleRepository.findBySeatId(seatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEAT_NOT_FOUND, "id=" + seatId));
    }

    private void checkAdmitted(Schedule schedule, Participant participant) {
        if (schedule.isPractice() && !queueService.isAdmitted(schedule.getId(), participant)) {
            throw new BusinessException(ErrorCode.NOT_ADMITTED);
        }
    }
}
