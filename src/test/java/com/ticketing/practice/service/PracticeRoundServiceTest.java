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
import com.ticketing.practice.domain.PracticeRound;
import com.ticketing.practice.dto.PracticeResultResponse;
import com.ticketing.practice.dto.PracticeResultStatus;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.practice.repository.PracticeRoundRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class PracticeRoundServiceTest {

    @Autowired
    PracticeRoundService practiceRoundService;
    @Autowired
    PracticeRoundRepository practiceRoundRepository;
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

        PracticeRoundResponse round = practiceRoundService.start(source.getId(), 10, null);

        ScheduleSeatsResponse seats = seatStatusService.findSeats(round.scheduleId());
        assertThat(round.scheduleId()).isNotEqualTo(source.getId());
        assertThat(round.botCount()).isEqualTo(10);
        assertThat(seats.seats()).extracting(SeatStatusResponse::seatNumber).containsExactly(1, 2);
        assertThat(seats.seats()).extracting(SeatStatusResponse::grade).containsExactly(SeatGrade.VIP, SeatGrade.S);
        assertThat(seats.seats()).extracting(SeatStatusResponse::status).containsOnly(SeatDisplayStatus.AVAILABLE);
    }

    @Test
    void 시작_직후에는_아직_예매할_수_없다() {
        PracticeRoundResponse round = practiceRoundService.start(source.getId(), 10, null);
        Long seatId = seatStatusService.findSeats(round.scheduleId()).seats().getFirst().seatId();

        assertThat(round.ticketOpenAt()).isAfter(LocalDateTime.now());
        assertThatThrownBy(() -> reservationService.reserve(member.getId(), seatId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TICKET_NOT_OPEN);
    }

    @Test
    void 연습용_회차는_공연의_회차_목록에_안_나온다() {
        practiceRoundService.start(source.getId(), 10, null);

        assertThat(scheduleService.findByConcertId(concert.getId()))
                .extracting(ScheduleResponse::id)
                .containsExactly(source.getId());
    }

    @Test
    void 없는_회차로는_시작할_수_없다() {
        assertThatThrownBy(() -> practiceRoundService.start(Long.MAX_VALUE, 10, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
    }

    @Test
    void 예매에_성공하면_좌석과_걸린_시간과_순서가_결과에_나온다() {
        PracticeRound round = savedOpenedRound();
        Member bot = memberRepository.save(new Member("먼저온봇", true));
        reservationService.reserve(bot.getId(), seatId(round, 0));
        reservationService.reserve(member.getId(), seatId(round, 1));

        PracticeResultResponse result = practiceRoundService.findResult(member.getId(), round.getId());

        assertThat(result.status()).isEqualTo(PracticeResultStatus.SUCCESS);
        assertThat(result.reserved().seatNumber()).isEqualTo(2);
        assertThat(result.reserved().order()).isEqualTo(2);
        assertThat(result.reserved().elapsedMs()).isBetween(10_000L, 60_000L);
    }

    @Test
    void 자리가_남았으면_진행_중이고_예매하지_못하고_매진되면_실패다() {
        PracticeRound round = savedOpenedRound();
        Member bot = memberRepository.save(new Member("먼저온봇", true));

        reservationService.reserve(bot.getId(), seatId(round, 0));
        assertThat(practiceRoundService.findResult(member.getId(), round.getId()).status())
                .isEqualTo(PracticeResultStatus.IN_PROGRESS);

        reservationService.reserve(bot.getId(), seatId(round, 1));
        PracticeResultResponse result = practiceRoundService.findResult(member.getId(), round.getId());
        assertThat(result.status()).isEqualTo(PracticeResultStatus.FAILED);
        assertThat(result.reserved()).isNull();
    }

    @Test
    void 최근_기록은_최신순이고_여러_좌석을_예매해도_한_줄이다() {
        PracticeRound first = savedOpenedRound();
        PracticeRound second = savedOpenedRound();
        reservationService.reserve(member.getId(), seatId(first, 0));
        reservationService.reserve(member.getId(), seatId(first, 1));

        assertThat(practiceRoundService.findRecentResults(member.getId()))
                .extracting(PracticeResultResponse::id)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void 없는_연습이면_PRACTICE_ROUND_NOT_FOUND() {
        assertThatThrownBy(() -> practiceRoundService.findResult(member.getId(), Long.MAX_VALUE))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PRACTICE_ROUND_NOT_FOUND);
    }

    @Test
    void 정한_시각에_열리고_그전에는_예정_상태다() {
        LocalDateTime openAt = LocalDateTime.now().plusHours(3).truncatedTo(ChronoUnit.MINUTES);

        PracticeRoundResponse round = practiceRoundService.start(source.getId(), 10, openAt);

        assertThat(round.ticketOpenAt()).isEqualTo(openAt);
        assertThat(practiceRoundService.findResult(member.getId(), round.id()).status())
                .isEqualTo(PracticeResultStatus.SCHEDULED);
    }

    @Test
    void 아직_열리지_않은_연습만_봇을_다시_예약한다() {
        PracticeRound opened = savedOpenedRound();
        PracticeRoundResponse upcoming = practiceRoundService.start(source.getId(), 10, LocalDateTime.now().plusHours(1));

        List<PracticeStartedEvent> events = practiceRoundService.findUpcoming();

        assertThat(events).extracting(PracticeStartedEvent::scheduleId)
                .contains(upcoming.scheduleId())
                .doesNotContain(opened.getSchedule().getId());
        assertThat(events.getFirst().botIds()).hasSize(10).doesNotHaveDuplicates();
    }

    private PracticeRound savedOpenedRound() {
        Schedule opened = scheduleRepository.save(Schedule.practiceOf(source, LocalDateTime.now().minusSeconds(10)));
        seatRepository.save(new Seat(opened, 1, SeatGrade.VIP, 150_000L));
        seatRepository.save(new Seat(opened, 2, SeatGrade.S, 120_000L));
        return practiceRoundRepository.save(new PracticeRound(opened, 10));
    }

    private Long seatId(PracticeRound round, int index) {
        return seatStatusService.findSeats(round.getSchedule().getId()).seats().get(index).seatId();
    }
}
