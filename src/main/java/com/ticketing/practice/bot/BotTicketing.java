package com.ticketing.practice.bot;

import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueAdmittedEvent;
import com.ticketing.queue.service.QueueService;
import com.ticketing.reservation.service.SeatStatusService;
import com.ticketing.reservation.service.TicketingService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 입장한 봇이 사람과 같은 {@link TicketingService}로 좌석을 잡고 예매한 뒤 대기열에서 나간다.
 */
@Component
@RequiredArgsConstructor
public class BotTicketing {

    private static final Set<ErrorCode> LOST_SEAT_ERRORS =
            EnumSet.of(ErrorCode.SEAT_ALREADY_HELD, ErrorCode.SEAT_ALREADY_RESERVED);

    private final BotMemberPool botMemberPool;
    private final QueueService queueService;
    private final SeatStatusService seatStatusService;
    private final TicketingService ticketingService;

    @EventListener
    public void reserveAdmittedBots(QueueAdmittedEvent event) {
        List<Participant> bots = event.participants().stream().filter(Participant::isBot).toList();
        if (bots.isEmpty()) {
            return;
        }

        List<Long> memberIds = botMemberPool.findIds();
        for (int i = 0; i < bots.size(); i++) {
            Participant bot = bots.get(i);
            Long memberId = memberIds.get(i % memberIds.size());
            BotThreads.start(bot, () -> {
                try {
                    reserveAnySeat(event.scheduleId(), bot, memberId);
                } finally {
                    queueService.leave(event.scheduleId(), bot);
                }
            });
        }
    }

    private void reserveAnySeat(Long scheduleId, Participant bot, Long memberId) throws InterruptedException {
        while (true) {
            Optional<Long> seatId = seatStatusService.findRandomAvailableSeatId(scheduleId);
            if (seatId.isEmpty()) {
                return;
            }

            Thread.sleep(BotTiming.reactionMs());
            if (!hold(bot, seatId.get())) {
                continue;
            }

            Thread.sleep(BotTiming.confirmMs());
            ticketingService.reserve(bot, memberId, seatId.get());
            return;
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
}
