package com.ticketing.practice.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.concert.domain.*;
import com.ticketing.concert.dto.ScheduleResponse;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.concert.service.ScheduleService;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.reservation.dto.ScheduleSeatsResponse;
import com.ticketing.reservation.dto.SeatDisplayStatus;
import com.ticketing.reservation.dto.SeatStatusResponse;
import com.ticketing.reservation.service.ReservationService;
import com.ticketing.reservation.service.SeatStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional // 스레드가 하나라 테스트가 끝나면 자동 롤백된다
class PracticeRoundServiceTest {

    @Autowired
    PracticeRoundService practiceRoundService;
    @Autowired
    ReservationService reservationService;
    @Autowired
    SeatStatusService seatStatusService;
    @Autowired
    ScheduleService scheduleService;
    @Autowired
    ConcertRepository concertRepository;
    @Autowired
    ScheduleRepository scheduleRepository;
    @Autowired
    SeatRepository seatRepository;
    @Autowired
    MemberRepository memberRepository;

    private Concert concert;
    private Schedule source;
    private Seat sourceSeat;
    private Member member;

    @BeforeEach
    void setUp() {
        concert = concertRepository.save(new Concert("연습 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        source = scheduleRepository.save(new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0),
                LocalDateTime.of(2026, 1, 1, 20, 0)));
        sourceSeat = seatRepository.save(new Seat(source, 1, SeatGrade.VIP, 150_000L));
        seatRepository.save(new Seat(source, 2, SeatGrade.S, 120_000L));
        member = memberRepository.save(new Member("연습테스터", false));
    }

    @Test
    void 원본이_팔렸어도_같은_구성의_빈_좌석으로_시작한다() {
        reservationService.reserve(member.getId(), sourceSeat.getId());

        PracticeRoundResponse round = practiceRoundService.start(source.getId(), 10);

        ScheduleSeatsResponse seats = seatStatusService.findSeats(round.scheduleId());
        assertThat(round.scheduleId()).isNotEqualTo(source.getId());
        assertThat(round.botCount()).isEqualTo(10);
        assertThat(seats.seats()).extracting(SeatStatusResponse::seatNumber).containsExactly(1, 2);
        assertThat(seats.seats()).extracting(SeatStatusResponse::grade).containsExactly(SeatGrade.VIP, SeatGrade.S);
        assertThat(seats.seats()).extracting(SeatStatusResponse::status).containsOnly(SeatDisplayStatus.AVAILABLE);
    }

    @Test
    void 시작_직후에는_아직_예매할_수_없다() {
        PracticeRoundResponse round = practiceRoundService.start(source.getId(), 10);
        Long seatId = seatStatusService.findSeats(round.scheduleId()).seats().getFirst().seatId();

        assertThat(round.ticketOpenAt()).isAfter(LocalDateTime.now());
        assertThatThrownBy(() -> reservationService.reserve(member.getId(), seatId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TICKET_NOT_OPEN);
    }

    @Test
    void 연습용_회차는_공연의_회차_목록에_안_나온다() {
        practiceRoundService.start(source.getId(), 10);

        assertThat(scheduleService.findByConcertId(concert.getId()))
                .extracting(ScheduleResponse::id)
                .containsExactly(source.getId());
    }

    @Test
    void 없는_회차로는_시작할_수_없다() {
        assertThatThrownBy(() -> practiceRoundService.start(Long.MAX_VALUE, 10))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
    }
}
