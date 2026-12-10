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

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationService {

    private final MemberRepository memberRepository;
    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;

    @Transactional
    public Long reserve(Long memberId, Long seatId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "id=" + memberId));
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEAT_NOT_FOUND, "id=" + seatId));

        // 이미 팔린 좌석을 빠르게 거절한다. 동시에 들어온 요청은 여기서 다 같이 통과할 수 있다
        if (reservationRepository.existsBySeatIdAndStatusNot(seatId, ReserveStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED, "seatId=" + seatId);
        }

        Reservation reservation = new Reservation(member, seat, seat.getSchedule());

        try {
            // 동시에 통과한 요청은 DB의 UNIQUE 제약이 한 건만 남기고 막는다
            return reservationRepository.saveAndFlush(reservation).getId();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED, "seatId=" + seatId);
        }
    }
}
