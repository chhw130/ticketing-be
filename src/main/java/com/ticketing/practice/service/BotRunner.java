package com.ticketing.practice.service;

import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueAdmittedEvent;
import com.ticketing.queue.service.QueueService;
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
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 봇은 오픈 후 각자 다른 시각에 줄을 서고, 입장하면 사람과 같은 {@link ReservationService}로 예매한 뒤 나간다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BotRunner {

    // 오픈 직후에 몰리고 갈수록 뜸해지도록 지수분포로 도착한다. 평균 2.2초, 늦어도 10초
    private static final int MIN_ARRIVAL_MS = 200;
    private static final int MEAN_ARRIVAL_MS = 2000;
    private static final int MAX_ARRIVAL_MS = 10_000;

    private static final int MIN_REACTION_MS = 200;
    private static final int MAX_REACTION_MS = 1500;

    private final TaskScheduler taskScheduler;
    private final PracticeRoundService practiceRoundService;
    private final QueueService queueService;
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
        // 스케줄러 스레드가 하나라서, 봇 실행이 다른 예약을 막지 않도록 별도 스레드에서 돌린다
        taskScheduler.schedule(
                () -> Thread.startVirtualThread(() -> sendToQueue(event.scheduleId(), event.botCount())), openAt);
    }

    void sendToQueue(Long scheduleId, int botCount) {
        log.info("봇 출발: scheduleId={}, {}명", scheduleId, botCount);
        for (int number = 1; number <= botCount; number++) {
            Participant bot = Participant.ofBot(number);
            Thread.startVirtualThread(() -> runSafely(bot, () -> {
                Thread.sleep(randomArrivalMs());
                queueService.enter(scheduleId, bot);
            }));
        }
    }

    @EventListener
    public void reserveAdmittedBots(QueueAdmittedEvent event) {
        List<Participant> bots = event.participants().stream().filter(Participant::isBot).toList();
        if (bots.isEmpty()) return;

        List<Long> memberIds = practiceRoundService.findBotMemberIds();
        for (int i = 0; i < bots.size(); i++) {
            Participant bot = bots.get(i);
            Long memberId = memberIds.get(i % memberIds.size());
            Thread.startVirtualThread(() -> runSafely(bot, () -> {
                try {
                    reserveAnySeat(event.scheduleId(), memberId);
                } finally {
                    queueService.leave(event.scheduleId(), bot);
                }
            }));
        }
    }

    private void reserveAnySeat(Long scheduleId, Long memberId) throws InterruptedException {
        while (true) {
            Optional<Long> seatId = seatStatusService.findRandomAvailableSeatId(scheduleId);
            if (seatId.isEmpty()) return;

            Thread.sleep(ThreadLocalRandom.current().nextInt(MIN_REACTION_MS, MAX_REACTION_MS + 1));
            if (reserve(memberId, seatId.get())) return;
        }
    }

    private boolean reserve(Long memberId, Long seatId) {
        try {
            reservationService.reserve(memberId, seatId);
            return true;
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.SEAT_ALREADY_RESERVED) return false;
            throw e;
        }
    }

    private long randomArrivalMs() {
        double exponential = -MEAN_ARRIVAL_MS * Math.log(1 - ThreadLocalRandom.current().nextDouble());
        return Math.min(MAX_ARRIVAL_MS, MIN_ARRIVAL_MS + (long) exponential);
    }

    private void runSafely(Participant bot, BotAction action) {
        try {
            action.run();
        } catch (Exception e) {
            log.warn("봇 중단: {}, {}", bot.key(), e.toString());
        }
    }

    @FunctionalInterface
    private interface BotAction {
        void run() throws Exception;
    }
}
