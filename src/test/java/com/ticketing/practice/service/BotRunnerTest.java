package com.ticketing.practice.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.concert.domain.*;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.reservation.domain.Reservation;
import com.ticketing.reservation.domain.ReserveStatus;
import com.ticketing.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// 봇이 별도 스레드에서 동작하므로 @Transactional 롤백을 쓸 수 없다
@SpringBootTest
@Import(TestcontainersConfig.class)
class BotRunnerTest {

    private static final int SEATS = 10;

    @Autowired
    BotRunner botRunner;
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

    private Concert concert;
    private Schedule schedule;
    private List<Seat> seats;
    private List<Member> bots;

    @BeforeEach
    void setUp() {
        concert = concertRepository.save(new Concert("봇 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        schedule = scheduleRepository.save(new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0),
                LocalDateTime.of(2026, 1, 1, 20, 0)));
        seats = seatRepository.saveAll(IntStream.rangeClosed(1, SEATS)
                .mapToObj(i -> new Seat(schedule, i, SeatGrade.VIP, 150_000L))
                .toList());
        bots = memberRepository.saveAll(IntStream.rangeClosed(1, 30)
                .mapToObj(i -> new Member("테스트봇" + i, true))
                .toList());
    }

    @AfterEach
    void cleanUp() {
        reservationRepository.deleteAll(findReservations());
        seatRepository.deleteAll(seats);
        scheduleRepository.delete(schedule);
        concertRepository.delete(concert);
        memberRepository.deleteAll(bots);
    }

    @Test
    void 봇이_좌석보다_많으면_좌석_수만큼만_겹치지_않게_예매한다() {
        int success = botRunner.run(schedule.getId(), botIds(30));

        assertThat(success).isEqualTo(SEATS);
        assertThat(findReservations()).hasSize(SEATS);
        assertThat(findReservations()).extracting(r -> r.getSeat().getId()).doesNotHaveDuplicates();
        assertThat(findReservations()).extracting(r -> r.getMember().getId()).doesNotHaveDuplicates();
    }

    @Test
    void 봇이_좌석보다_적으면_모든_봇이_한_자리씩_예매한다() {
        int success = botRunner.run(schedule.getId(), botIds(5));

        assertThat(success).isEqualTo(5);
        assertThat(findReservations()).hasSize(5);
    }

    private List<Long> botIds(int count) {
        return bots.stream().limit(count).map(Member::getId).toList();
    }

    private List<Reservation> findReservations() {
        return reservationRepository.findByScheduleIdAndStatusNot(schedule.getId(), ReserveStatus.CANCELED);
    }
}
