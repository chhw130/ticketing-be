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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationService {

    private final MemberRepository memberRepository;
    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;

    // TODO: 동시 요청 시 중복 예매 가능. 락 또는 UNIQUE 적용 필요
    @Transactional
    public Long reserve(Long memberId, Long seatId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "id=" + memberId));
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEAT_NOT_FOUND, "id=" + seatId));

        if (reservationRepository.existsBySeatIdAndStatusNot(seatId, ReserveStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED, "seatId=" + seatId);
        }

        Reservation reservation = new Reservation(member, seat, seat.getSchedule());

        return reservationRepository.save(reservation).getId();
    }
}
