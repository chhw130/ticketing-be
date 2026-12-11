package com.ticketing.practice.service;

import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.reservation.dto.SeatDisplayStatus;
import com.ticketing.reservation.dto.SeatStatusResponse;
import com.ticketing.reservation.service.ReservationService;
import com.ticketing.reservation.service.SeatStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 오픈 시각에 봇을 출발시킨다. 봇은 사람과 같은 {@link ReservationService}로 예매한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BotRunner {

    private static final int MIN_REACTION_MS = 200;
    private static final int MAX_REACTION_MS = 1500;

    private final TaskScheduler taskScheduler;
    private final PracticeRoundService practiceRoundService;
    private final SeatStatusService seatStatusService;
    private final ReservationService reservationService;

    // 예약은 메모리에만 있으므로, 서버가 다시 뜨면 아직 열리지 않은 연습의 봇을 다시 예약한다
    @EventListener(ApplicationReadyEvent.class)
    public void rescheduleUpcoming() {
        practiceRoundService.findUpcoming().forEach(this::scheduleBots);
    }

    // 커밋 이후에만 예약해서, 롤백된 연습에는 봇이 출발하지 않는다
    @TransactionalEventListener
    public void scheduleBots(PracticeStartedEvent event) {
        Instant openAt = event.openAt().atZone(ZoneId.systemDefault()).toInstant();
        // 스케줄러 스레드가 하나라서, 봇 실행이 다른 연습의 출발을 막지 않도록 별도 스레드에서 돌린다
        taskScheduler.schedule(
                () -> Thread.startVirtualThread(() -> run(event.scheduleId(), event.botIds())), openAt);
    }

    /** 모든 봇이 끝날 때까지 기다린 뒤 예매에 성공한 봇 수를 반환한다. */
    int run(Long scheduleId, List<Long> botIds) {
        AtomicInteger success = new AtomicInteger();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Long botId : botIds) {
                executor.submit(() -> {
                    if (tryReserve(scheduleId, botId)) success.incrementAndGet();
                });
            }
        }
        log.info("봇 종료: scheduleId={}, 봇 {}명 중 {}명 예매", scheduleId, botIds.size(), success.get());
        return success.get();
    }

    private boolean tryReserve(Long scheduleId, Long botId) {
        try {
            while (true) {
                List<Long> seatIds = findAvailableSeatIds(scheduleId);
                if (seatIds.isEmpty()) return false;

                ThreadLocalRandom random = ThreadLocalRandom.current();
                Long seatId = seatIds.get(random.nextInt(seatIds.size()));
                Thread.sleep(random.nextInt(MIN_REACTION_MS, MAX_REACTION_MS + 1));

                if (reserve(botId, seatId)) return true;
            }
        } catch (Exception e) {
            log.warn("봇 중단: botId={}, {}", botId, e.toString());
            return false;
        }
    }

    private boolean reserve(Long botId, Long seatId) {
        try {
            reservationService.reserve(botId, seatId);
            return true;
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.SEAT_ALREADY_RESERVED) return false;
            throw e;
        }
    }

    private List<Long> findAvailableSeatIds(Long scheduleId) {
        return seatStatusService.findSeats(scheduleId).seats().stream()
                .filter(seat -> seat.status() == SeatDisplayStatus.AVAILABLE)
                .map(SeatStatusResponse::seatId)
                .toList();
    }
}
