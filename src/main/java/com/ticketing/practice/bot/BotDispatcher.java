package com.ticketing.practice.bot;

import com.ticketing.practice.service.PracticeRoundService;
import com.ticketing.practice.service.PracticeStartedEvent;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.time.ZoneId;

/**
 * 연습이 열리면 봇을 출발시켜 대기열에 세운다. 봇마다 다른 시각에 도착한다.
 * 입장한 뒤의 일은 {@link BotTicketing}이 맡는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BotDispatcher {

    private final TaskScheduler taskScheduler;
    private final PracticeRoundService practiceRoundService;
    private final QueueService queueService;

    // 출발 타이머는 메모리에만 있어 재시작하면 사라지므로, 아직 열리지 않은 연습의 타이머를 다시 건다
    @EventListener(ApplicationReadyEvent.class)
    public void rescheduleUpcoming() {
        practiceRoundService.findUpcoming().forEach(this::scheduleBots);
    }

    // 커밋 이후에만 걸어서, 롤백된 연습에는 봇이 출발하지 않는다
    @TransactionalEventListener
    public void scheduleBots(PracticeStartedEvent event) {
        Instant openAt = event.openAt().atZone(ZoneId.systemDefault()).toInstant();
        // 스케줄러 스레드가 하나라서, 봇 출발이 다른 예약 작업을 막지 않도록 넘긴다
        taskScheduler.schedule(
                () -> Thread.startVirtualThread(() -> sendToQueue(event.scheduleId(), event.botCount())), openAt);
    }

    void sendToQueue(Long scheduleId, int botCount) {
        log.info("봇 출발: scheduleId={}, {}명", scheduleId, botCount);
        for (int number = 1; number <= botCount; number++) {
            Participant bot = Participant.ofBot(number);
            BotThreads.start(bot, () -> {
                Thread.sleep(BotTiming.arrivalMs());
                queueService.enter(scheduleId, bot);
            });
        }
    }
}
