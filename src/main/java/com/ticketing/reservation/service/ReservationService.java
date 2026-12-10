package com.ticketing.reservation.service;

import com.ticketing.concert.domain.Seat;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.reservation.domain.Reservation;
import com.ticketing.reservation.domain.ReserveStatus;
import com.ticketing.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationService {

    private final MemberRepository memberRepository;
    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;

    @Transactional
    public Long reserve(Long memberId, Long seatId) {
        // 락을 기다리기 전에 다른 조회를 하면 락을 얻은 뒤에도 앞사람의 예매가 안 보인다
        Seat seat = seatRepository.findByIdForUpdate(seatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEAT_NOT_FOUND, "id=" + seatId));
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "id=" + memberId));

        // 프론트 버튼이 막혀 있어도 API를 직접 부를 수 있으니 서버 시계로 다시 확인한다. 봇도 같은 검사를 거친다
        if (!seat.getSchedule().isOpen(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.TICKET_NOT_OPEN);
        }

        // 같은 좌석은 락 덕분에 한 명씩 들어오므로, 앞사람이 예매했으면 여기서 걸린다
        if (reservationRepository.existsBySeatIdAndStatusNot(seatId, ReserveStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED, "seatId=" + seatId);
        }

        Reservation reservation = new Reservation(member, seat, seat.getSchedule());

        try {
            // 락을 거치지 않은 예매가 생기더라도 DB의 UNIQUE 제약이 막는다 (최후 방어선)
            return reservationRepository.saveAndFlush(reservation).getId();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED, "seatId=" + seatId);
        }
    }
}
