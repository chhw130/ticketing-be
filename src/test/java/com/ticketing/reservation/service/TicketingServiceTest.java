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
import com.ticketing.queue.service.QueueService;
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
@Transactional
class TicketingServiceTest {

    @Autowired
    TicketingService ticketingService;
    @Autowired
    QueueService queueService;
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

    @BeforeEach
    void setUp() {
        LocalDateTime opened = LocalDateTime.now().minusSeconds(10);
        Concert concert = concertRepository.save(new Concert("입장 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        normal = scheduleRepository.save(new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0), opened));
        practice = scheduleRepository.save(Schedule.practiceOf(normal, opened));
        member = memberRepository.save(new Member("입장테스터", false));
    }

    @Test
    void 연습_회차는_입장하지_않으면_예매할_수_없다() {
        Long seatId = saveSeat(practice);

        assertThatThrownBy(() -> ticketingService.reserve(member.getId(), seatId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NOT_ADMITTED);
    }

    @Test
    void 입장하면_예매되고_자리를_비운다() {
        Participant participant = Participant.ofMember(member.getId());
        queueService.enter(practice.getId(), participant);
        queueService.admit(practice.getId());

        assertThat(ticketingService.reserve(member.getId(), saveSeat(practice))).isNotNull();
        assertThat(queueService.isAdmitted(practice.getId(), participant)).isFalse();
    }

    @Test
    void 일반_회차는_대기열_없이_예매된다() {
        assertThat(ticketingService.reserve(member.getId(), saveSeat(normal))).isNotNull();
    }

    private Long saveSeat(Schedule schedule) {
        return seatRepository.save(new Seat(schedule, 1, SeatGrade.VIP, 150_000L)).getId();
    }
}
