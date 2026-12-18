package com.ticketing.practice.bot;

import com.ticketing.queue.domain.Participant;
import lombok.extern.slf4j.Slf4j;

/**
 * 봇 하나가 실패해도 다른 봇과 서버에 영향이 없도록, 봇마다 가상 스레드에서 실행하고 예외는 로그로만 남긴다.
 */
@Slf4j
final class BotThreads {

    private BotThreads() {
    }

    static void start(Participant bot, BotAction action) {
        Thread.startVirtualThread(() -> {
            try {
                action.run();
            } catch (Exception e) {
                log.warn("봇 중단: {}, {}", bot.key(), e.toString());
            }
        });
    }

    @FunctionalInterface
    interface BotAction {
        void run() throws Exception;
    }
}
