package com.ticketing.practice.service;

import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.practice.domain.BotTiming;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueAdmittedEvent;
import com.ticketing.queue.service.QueueService;
import com.ticketing.reservation.service.SeatStatusService;
import com.ticketing.reservation.service.TicketingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 봇은 오픈 후 각자 다른 시각에 줄을 서고, 입장하면 사람과 같은 {@link TicketingService}로 좌석을 잡고 예매한 뒤 나간다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BotRunner {

    private static final Set<ErrorCode> LOST_SEAT_ERRORS =
            EnumSet.of(ErrorCode.SEAT_ALREADY_HELD, ErrorCode.SEAT_ALREADY_RESERVED);

    private final TaskScheduler taskScheduler;
    private final PracticeRoundService practiceRoundService;
    private final QueueService queueService;
    private final SeatStatusService seatStatusService;
    private final TicketingService ticketingService;

    // 예약은 메모리에만 있으므로, 서버가 다시 뜨면 아직 열리지 않은 연습의 봇을 다시 스케줄링한다
    @EventListener(ApplicationReadyEvent.class)
    public void rescheduleUpcoming() {
        practiceRoundService.findUpcoming().forEach(this::scheduleBots);
    }

    // 커밋 이후에만 예약해서, 롤백 x
    @TransactionalEventListener
    public void scheduleBots(PracticeStartedEvent event) {
        Instant openAt = event.openAt().atZone(ZoneId.systemDefault()).toInstant();

        taskScheduler.schedule(
                () -> Thread.startVirtualThread(() -> sendToQueue(event.scheduleId(), event.botCount())), openAt);
    }


    void sendToQueue(Long scheduleId, int botCount) {
        log.info("봇 출발: scheduleId={}, {}명", scheduleId, botCount);
        for (int number = 1; number <= botCount; number++) {
            Participant bot = Participant.ofBot(number);
            Thread.startVirtualThread(() -> runSafely(bot, () -> {
                Thread.sleep(BotTiming.arrivalMs());
                queueService.enter(scheduleId, bot);
            }));
        }
    }

    @EventListener
    public void reserveAdmittedBots(QueueAdmittedEvent event) {
        List<Participant> bots = event.participants().stream().filter(Participant::isBot).toList();
        if (bots.isEmpty()) {
            return;
        }

        List<Long> memberIds = practiceRoundService.findBotMemberIds();
        for (int i = 0; i < bots.size(); i++) {
            Participant bot = bots.get(i);
            Long memberId = memberIds.get(i % memberIds.size());
            Thread.startVirtualThread(() -> runSafely(bot, () -> {
                try {
                    reserveAnySeat(event.scheduleId(), bot, memberId);
                } finally {
                    queueService.leave(event.scheduleId(), bot);
                }
            }));
        }
    }

    private void reserveAnySeat(Long scheduleId, Participant bot, Long memberId) throws InterruptedException {
        while (true) {
            Optional<Long> seatId = seatStatusService.findRandomAvailableSeatId(scheduleId);
            if (seatId.isEmpty()) return;

            Thread.sleep(BotTiming.reactionMs());
            if (!hold(bot, seatId.get())) continue;

            Thread.sleep(BotTiming.confirmMs());
            ticketingService.reserve(bot, memberId, seatId.get());
            return;
        }
    }

    private void runSafely(Participant bot, BotAction action) {
        try {
            action.run();
        } catch (Exception e) {
            log.warn("봇 중단: {}, {}", bot.key(), e.toString());
        }
    }

    private boolean hold(Participant bot, Long seatId) {
        try {
            ticketingService.hold(bot, seatId);
            return true;
        } catch (BusinessException e) {
            if (LOST_SEAT_ERRORS.contains(e.getErrorCode())) return false;
            throw e;
        }
    }

    @FunctionalInterface
    private interface BotAction {
        void run() throws Exception;
    }


}
