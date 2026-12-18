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
import com.ticketing.practice.dto.UpcomingPracticeResponse;
import com.ticketing.practice.repository.PracticeRoundRepository;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueEnteredEvent;
import com.ticketing.reservation.dto.SeatStatusResponse;
import com.ticketing.reservation.dto.SectionStatusResponse;
import com.ticketing.reservation.service.ReservationWriter;
import com.ticketing.reservation.service.TicketingService;
import com.ticketing.reservation.service.SeatStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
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
    ReservationWriter reservationWriter;
    @Autowired
    TicketingService ticketingService;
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
    private Member member;

    @BeforeEach
    void setUp() {
        concert = concertRepository.save(new Concert("연습 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        source = scheduleRepository.save(new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0),
                LocalDateTime.of(2026, 1, 1, 20, 0)));
        member = memberRepository.save(new Member("연습테스터", false));
    }

    @Test
    void 구역_20개_2000석이_모두_빈_상태로_시작한다() {
        PracticeRoundResponse round = practiceRoundService.start(concert.getId(), 10, null);

        assertThat(round.scheduleId()).isNotEqualTo(source.getId());
        assertThat(round.botCount()).isEqualTo(10);

        List<SectionStatusResponse> sections = seatStatusService.findSections(round.scheduleId()).sections();
        assertThat(sections).hasSize(20);
        assertThat(sections).extracting(SectionStatusResponse::totalCount).containsOnly(100L);
        assertThat(sections).extracting(SectionStatusResponse::soldCount).containsOnly(0L);
        assertThat(sections.getFirst().grade()).isEqualTo(SeatGrade.VIP);
        assertThat(sections.getLast().grade()).isEqualTo(SeatGrade.B);

        List<SeatStatusResponse> lastSection = seatStatusService.findSectionSeats(round.scheduleId(), 20).seats();
        assertThat(lastSection).hasSize(100);
        assertThat(lastSection.getLast().seatNumber()).isEqualTo(2000);
    }

    @Test
    void 회차가_없는_공연도_연습할_수_있다() {
        scheduleRepository.delete(source);

        PracticeRoundResponse round = practiceRoundService.start(concert.getId(), 10, null);

        assertThat(seatStatusService.findSections(round.scheduleId()).startAt())
                .isEqualTo(LocalDateTime.of(2027, 5, 1, 19, 0));
    }

    @Test
    void 공연을_고르지_않으면_공연_없이_시작한다() {
        PracticeRoundResponse round = practiceRoundService.start(null, 10, null);

        assertThat(scheduleRepository.findById(round.scheduleId()).orElseThrow().getConcert()).isNull();
        assertThat(practiceRoundService.findResult(1L, round.id()).concertTitle()).isNull();
    }

    @Test
    void 시작_직후에는_아직_좌석을_선점할_수_없다() {
        PracticeRoundResponse round = practiceRoundService.start(concert.getId(), 10, null);
        Long seatId = seatStatusService.findSeats(round.scheduleId()).seats().getFirst().seatId();

        assertThat(round.ticketOpenAt()).isAfter(LocalDateTime.now());
        assertThatThrownBy(() -> ticketingService.hold(Participant.ofMember(member.getId()), seatId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TICKET_NOT_OPEN);
    }

    @Test
    void 연습용_회차는_공연의_회차_목록에_안_나온다() {
        practiceRoundService.start(concert.getId(), 10, null);

        assertThat(scheduleService.findByConcertId(concert.getId()))
                .extracting(ScheduleResponse::id)
                .containsExactly(source.getId());
    }

    @Test
    void 없는_공연으로는_시작할_수_없다() {
        assertThatThrownBy(() -> practiceRoundService.start(Long.MAX_VALUE, 10, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CONCERT_NOT_FOUND);
    }

    @Test
    void 예매에_성공하면_좌석과_걸린_시간과_순서가_결과에_나온다() {
        PracticeRound round = savedOpenedRound();
        Member bot = memberRepository.save(new Member("먼저온봇", true));
        reservationWriter.save(bot.getId(), seatId(round, 0));
        reservationWriter.save(member.getId(), seatId(round, 1));

        PracticeResultResponse result = practiceRoundService.findResult(member.getId(), round.getId());

        assertThat(result.status()).isEqualTo(PracticeResultStatus.SUCCESS);
        assertThat(result.reserved().seatNumber()).isEqualTo(2);
        assertThat(result.reserved().order()).isEqualTo(2);
        assertThat(result.reserved().elapsedMs()).isBetween(10_000L, 60_000L);
    }

    @Test
    void 처음_줄_선_순번과_시각만_결과에_남는다() {
        PracticeRound round = savedOpenedRound();
        Long scheduleId = round.getSchedule().getId();
        LocalDateTime openAt = round.getSchedule().getTicketOpenAt();

        practiceRoundService.recordQueueEntry(new QueueEnteredEvent(scheduleId, member.getId(), 1204, openAt.plusNanos(800_000_000)));
        practiceRoundService.recordQueueEntry(new QueueEnteredEvent(scheduleId, member.getId(), 4000, openAt.plusSeconds(90)));

        PracticeResultResponse result = practiceRoundService.findResult(member.getId(), round.getId());
        assertThat(result.queue().rank()).isEqualTo(1204);
        assertThat(result.queue().elapsedMs()).isBetween(799L, 801L);
    }

    @Test
    void 자리가_남았으면_진행_중이고_예매하지_못하고_매진되면_실패다() {
        PracticeRound round = savedOpenedRound();
        Member bot = memberRepository.save(new Member("먼저온봇", true));

        reservationWriter.save(bot.getId(), seatId(round, 0));
        assertThat(practiceRoundService.findResult(member.getId(), round.getId()).status())
                .isEqualTo(PracticeResultStatus.IN_PROGRESS);

        reservationWriter.save(bot.getId(), seatId(round, 1));
        PracticeResultResponse result = practiceRoundService.findResult(member.getId(), round.getId());
        assertThat(result.status()).isEqualTo(PracticeResultStatus.FAILED);
        assertThat(result.reserved()).isNull();
    }

    @Test
    void 최근_기록은_최신순이고_여러_좌석을_예매해도_한_줄이다() {
        PracticeRound first = savedOpenedRound();
        PracticeRound second = savedOpenedRound();
        reservationWriter.save(member.getId(), seatId(first, 0));
        reservationWriter.save(member.getId(), seatId(first, 1));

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

        PracticeRoundResponse round = practiceRoundService.start(concert.getId(), 10, openAt);

        assertThat(round.ticketOpenAt()).isEqualTo(openAt);
        assertThat(practiceRoundService.findResult(member.getId(), round.id()).status())
                .isEqualTo(PracticeResultStatus.SCHEDULED);
    }

    @Test
    void 오픈_예정_연습만_빨리_열리는_순으로_조회한다() {
        LocalDateTime now = LocalDateTime.now();
        savedOpenedRound();
        Long later = practiceRoundService.start(concert.getId(), 10, now.plusHours(2)).id();
        Long sooner = practiceRoundService.start(concert.getId(), 10, now.plusHours(1)).id();

        List<UpcomingPracticeResponse> upcoming = practiceRoundService.findUpcomingRounds();

        assertThat(upcoming).extracting(UpcomingPracticeResponse::id).containsExactly(sooner, later);
        assertThat(upcoming.getFirst().millisUntilOpen()).isBetween(1L, Duration.ofHours(1).toMillis());
    }

    @Test
    void 아직_열리지_않은_연습만_봇을_다시_예약한다() {
        PracticeRound opened = savedOpenedRound();
        PracticeRoundResponse upcoming = practiceRoundService.start(concert.getId(), 10, LocalDateTime.now().plusHours(1));

        List<PracticeStartedEvent> events = practiceRoundService.findUpcoming();

        assertThat(events).extracting(PracticeStartedEvent::scheduleId)
                .contains(upcoming.scheduleId())
                .doesNotContain(opened.getSchedule().getId());
    }

    private PracticeRound savedOpenedRound() {
        Schedule opened = scheduleRepository.save(Schedule.practiceOf(concert, LocalDateTime.now().minusSeconds(10)));
        seatRepository.save(new Seat(opened, 1, SeatGrade.VIP, 150_000L));
        seatRepository.save(new Seat(opened, 2, SeatGrade.S, 120_000L));
        return practiceRoundRepository.save(new PracticeRound(opened, 10));
    }

    private Long seatId(PracticeRound round, int index) {
        return seatStatusService.findSeats(round.getSchedule().getId()).seats().get(index).seatId();
    }
}
