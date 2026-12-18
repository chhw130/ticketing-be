package com.ticketing.reservation.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.concert.domain.*;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.reservation.domain.Reservation;
import com.ticketing.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// 스레드를 하나만 쓰는 테스트라 @Transactional을 붙여도 된다. 테스트가 끝나면 자동으로 롤백된다
@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class ReservationWriterTest {

    @Autowired
    ReservationWriter reservationWriter;
    @Autowired
    ConcertRepository concertRepository;
    @Autowired
    ScheduleRepository scheduleRepository;
    @Autowired
    SeatRepository seatRepository;
    @Autowired
    MemberRepository memberRepository;
    @Autowired
    ReservationRepository reservationRepository;

    @Test
    void 예매가_저장된다() {
        Member member = saveMember();
        Seat seat = saveSeat(LocalDateTime.now().minusSeconds(1));

        Long id = reservationWriter.save(member.getId(), seat.getId());

        Reservation reservation = reservationRepository.findById(id).orElseThrow();
        assertThat(reservation.getSeat().getId()).isEqualTo(seat.getId());
    }

    private Member saveMember() {
        return memberRepository.save(new Member("예매테스터", false));
    }

    private Seat saveSeat(LocalDateTime ticketOpenAt) {
        Concert concert = concertRepository.save(new Concert("예매 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        Schedule schedule = scheduleRepository.save(
                new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0), ticketOpenAt));
        return seatRepository.save(new Seat(schedule, 1, SeatGrade.VIP, 150_000L));
    }
}
