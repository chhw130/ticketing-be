package com.ticketing.reservation.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.concert.domain.*;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.repository.QueueStore;
import com.ticketing.queue.service.QueueService;
import com.ticketing.reservation.dto.SeatDisplayStatus;
import com.ticketing.reservation.dto.SeatStatusResponse;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class TicketingServiceTest {

    @Autowired
    TicketingService ticketingService;
    @Autowired
    QueueService queueService;
    @Autowired
    QueueStore queueStore;
    @Autowired
    SeatStatusService seatStatusService;
    @Autowired
    StringRedisTemplate redis;
    @Autowired
    ConcertRepository concertRepository;
    @Autowired
    ScheduleRepository scheduleRepository;
    @Autowired
    SeatRepository seatRepository;
    @Autowired
    MemberRepository memberRepository;

    private Schedule normal;
    private Schedule practice;
    private Member member;
    private Participant me;
    private final Participant other = Participant.ofBot(1);

    @BeforeEach
    void setUp() {
        LocalDateTime opened = LocalDateTime.now().minusSeconds(10);
        Concert concert = concertRepository.save(new Concert("입장 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        normal = scheduleRepository.save(new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0), opened));
        practice = scheduleRepository.save(Schedule.practiceOf(normal.getConcert(), opened));
        member = memberRepository.save(new Member("입장테스터", false));
        me = Participant.ofMember(member.getId());
    }

    @Test
    void 오픈_전이면_좌석을_선점할_수_없다() {
        Schedule notOpened = scheduleRepository.save(new Schedule(normal.getConcert(),
                LocalDateTime.of(2027, 5, 1, 19, 0), LocalDateTime.now().plusHours(1)));
        Long seatId = saveSeat(notOpened, 1);

        assertError(() -> ticketingService.hold(me, seatId), ErrorCode.TICKET_NOT_OPEN);
    }

    @Test
    void 연습_회차는_입장하지_않으면_좌석을_선점할_수_없다() {
        Long seatId = saveSeat(practice, 1);

        assertError(() -> ticketingService.hold(me, seatId), ErrorCode.NOT_ADMITTED);
    }

    @Test
    void 선점한_좌석을_예매하면_선점과_입장_자리를_모두_비운다() {
        admit(me);
        Long seatId = saveSeat(practice, 1);

        ticketingService.hold(me, seatId);
        assertThat(ticketingService.reserve(me, member.getId(), seatId)).isNotNull();

        assertThat(ticketingService.findHold(practice.getId(), me)).isEmpty();
        assertThat(queueService.isAdmitted(practice.getId(), me)).isFalse();
    }

    @Test
    void 선점하지_않은_좌석은_예매할_수_없다() {
        Long seatId = saveSeat(normal, 1);

        assertError(() -> ticketingService.reserve(me, member.getId(), seatId), ErrorCode.SEAT_HOLD_EXPIRED);
    }

    @Test
    void 다른_사람이_선점한_좌석은_선점할_수_없고_취소하면_선점할_수_있다() {
        Long seatId = saveSeat(normal, 1);
        ticketingService.hold(other, seatId);

        assertError(() -> ticketingService.hold(me, seatId), ErrorCode.SEAT_ALREADY_HELD);
        assertThat(seatStatusService.findSeats(normal.getId()).seats())
                .extracting(SeatStatusResponse::status).containsExactly(SeatDisplayStatus.HELD);

        ticketingService.releaseHold(me, seatId);
        assertError(() -> ticketingService.hold(me, seatId), ErrorCode.SEAT_ALREADY_HELD);

        ticketingService.releaseHold(other, seatId);
        assertThat(ticketingService.hold(me, seatId).seatId()).isEqualTo(seatId);
    }

    @Test
    void 다른_좌석을_선점하면_이전_좌석은_풀린다() {
        Long first = saveSeat(normal, 1);
        Long second = saveSeat(normal, 2);

        ticketingService.hold(me, first);
        ticketingService.hold(me, second);

        assertThat(ticketingService.findHold(normal.getId(), me).orElseThrow().seatId()).isEqualTo(second);
        assertThat(ticketingService.hold(other, first).seatId()).isEqualTo(first);
    }

    @Test
    void 이미_예매된_좌석은_선점할_수_없다() {
        Long seatId = saveSeat(normal, 1);
        ticketingService.hold(other, seatId);
        ticketingService.reserve(other, member.getId(), seatId);

        assertError(() -> ticketingService.hold(me, seatId), ErrorCode.SEAT_ALREADY_RESERVED);
        assertThat(ticketingService.findHold(normal.getId(), me)).isEmpty();
    }

    @Test
    void 시간이_지나면_선점이_풀린다() throws InterruptedException {
        Long seatId = saveSeat(normal, 1);
        ticketingService.hold(other, seatId);
        redis.expire("hold:seat:" + seatId, Duration.ofMillis(50));
        Thread.sleep(100);

        assertError(() -> ticketingService.reserve(other, member.getId(), seatId), ErrorCode.SEAT_HOLD_EXPIRED);
        assertThat(ticketingService.hold(me, seatId).seatId()).isEqualTo(seatId);
    }

    private void admit(Participant participant) {
        queueService.enter(practice.getId(), participant);
        queueStore.admit(practice.getId());
    }

    private void assertError(ThrowingCallable action, ErrorCode expected) {
        assertThatThrownBy(action).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(expected);
    }

    private Long saveSeat(Schedule schedule, int seatNumber) {
        return seatRepository.save(new Seat(schedule, seatNumber, SeatGrade.VIP, 150_000L)).getId();
    }
}
