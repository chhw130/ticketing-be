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
import java.util.Queue;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// @Transactional을 붙이지 않는다. 붙이면 setUp에서 저장한 좌석이 커밋되지 않아 다른 스레드에서 보이지 않는다
@SpringBootTest
@Import(TestcontainersConfig.class)
class ReservationConcurrencyTest {

    private static final int PEOPLE = 100;

    @Autowired
    ReservationService reservationService;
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
    private Seat seat;
    private List<Member> members;

    @BeforeEach
    void setUp() {
        concert = concertRepository.save(new Concert("동시성 테스트 공연", "강남", Genre.CONCERT, null,
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 1)));
        schedule = scheduleRepository.save(new Schedule(concert, LocalDateTime.of(2027, 5, 1, 19, 0),
                LocalDateTime.of(2026, 1, 1, 20, 0)));
        seat = seatRepository.save(new Seat(schedule, 1, SeatGrade.VIP, 150_000L));
        members = memberRepository.saveAll(IntStream.rangeClosed(1, PEOPLE)
                .mapToObj(i -> new Member("경쟁자" + i, true))
                .toList());
    }

    @AfterEach
    void cleanUp() {
        reservationRepository.deleteAll(findReservations());
        seatRepository.delete(seat);
        scheduleRepository.delete(schedule);
        concertRepository.delete(concert);
        memberRepository.deleteAll(members);
    }

    @Test
    void 백_명이_같은_좌석을_동시에_예매하면_한_명만_성공한다() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(PEOPLE);
        CountDownLatch start = new CountDownLatch(1);      // 출발 신호
        CountDownLatch done = new CountDownLatch(PEOPLE);  // 모두 끝날 때까지 기다리는 용도
        AtomicInteger success = new AtomicInteger();
        AtomicInteger alreadyReserved = new AtomicInteger();
        Queue<Exception> unexpected = new ConcurrentLinkedQueue<>(); // 여러 스레드가 함께 써도 안전한 목록

        for (Member member : members) {
            pool.submit(() -> {
                try {
                    start.await();
                    reservationService.reserve(member.getId(), seat.getId());
                    success.incrementAndGet();
                } catch (BusinessException e) {
                    if (e.getErrorCode() == ErrorCode.SEAT_ALREADY_RESERVED) alreadyReserved.incrementAndGet();
                    else unexpected.add(e);
                } catch (Exception e) {
                    unexpected.add(e);
                } finally {
                    done.countDown(); // 실패해도 줄여야 done.await()가 끝난다
                }
            });
        }

        long startedAt = System.nanoTime();
        start.countDown();
        boolean finished = done.await(30, TimeUnit.SECONDS);
        long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000;
        pool.shutdownNow();

        System.out.printf("[동시성 결과] 성공 %d, 이미 예매됨 %d, 그 외 에러 %d, %dms%n",
                success.get(), alreadyReserved.get(), unexpected.size(), elapsedMs);

        assertThat(finished).isTrue();
        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(1);
        assertThat(alreadyReserved.get()).isEqualTo(PEOPLE - 1);
        assertThat(findReservations()).hasSize(1); // 응답뿐 아니라 DB에도 1건만 있어야 한다
    }

    @Test
    void 취소된_좌석은_다시_예매할_수_있고_그_뒤에는_또_막힌다() {
        Long firstId = reservationService.reserve(members.get(0).getId(), seat.getId());
        Reservation first = reservationRepository.findById(firstId).orElseThrow();
        first.cancel();
        reservationRepository.save(first);

        reservationService.reserve(members.get(1).getId(), seat.getId());

        assertThat(findReservations()).extracting(Reservation::getStatus)
                .containsExactlyInAnyOrder(ReserveStatus.CANCELED, ReserveStatus.CONFIRMED);
        assertThatThrownBy(() -> reservationService.reserve(members.get(2).getId(), seat.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEAT_ALREADY_RESERVED);
    }

    private List<Reservation> findReservations() {
        return reservationRepository.findAll().stream()
                .filter(r -> r.getSeat().getId().equals(seat.getId()))
                .toList();
    }
}
