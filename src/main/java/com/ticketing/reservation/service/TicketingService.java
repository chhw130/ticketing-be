package com.ticketing.reservation.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 대기열 입장 확인 → 예매 → 자리 반납. 대기열을 쓰지 않는 회차는 바로 예매한다.
 * {@link ReservationService#reserve}는 좌석 락이 트랜잭션의 첫 조회여야 하므로, 여기에는 @Transactional을 붙이지 않는다.
 */
@Service
@RequiredArgsConstructor
public class TicketingService {

    private final ScheduleRepository scheduleRepository;
    private final QueueService queueService;
    private final ReservationService reservationService;

    public Long reserve(Long memberId, Long seatId) {
        Schedule schedule = scheduleRepository.findBySeatId(seatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEAT_NOT_FOUND, "id=" + seatId));
        if (!schedule.isPractice()) return reservationService.reserve(memberId, seatId);

        Participant participant = Participant.ofMember(memberId);
        if (!queueService.isAdmitted(schedule.getId(), participant)) {
            throw new BusinessException(ErrorCode.NOT_ADMITTED);
        }
        Long reservationId = reservationService.reserve(memberId, seatId);
        queueService.leave(schedule.getId(), participant);
        return reservationId;
    }
}
