package com.ticketing.queue.service;

import com.ticketing.queue.domain.Participant;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class QueueScheduler {

    private final QueueService queueService;
    private final QueueStreamService queueStreamService;
    private final ApplicationEventPublisher eventPublisher;

    // TODO redis를 여러번 조회하지 않고 한번 조회로 대기열 상태 처리하기
    @Scheduled(fixedRateString = "${queue.admit-interval}")
    public void admitAll() {
        for (String id : queueService.findLiveScheduleIds()) {
            Long scheduleId = Long.valueOf(id);
            List<Participant> admitted = queueService.admit(scheduleId);
            if (!admitted.isEmpty()) {
                // bot 전용
                eventPublisher.publishEvent(new QueueAdmittedEvent(scheduleId, admitted));
            }
        }
        // 실제 티켓팅 사람
        queueStreamService.broadcast();
    }
}
