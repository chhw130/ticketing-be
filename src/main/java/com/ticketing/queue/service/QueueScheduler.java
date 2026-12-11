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

    @Scheduled(fixedRateString = "${queue.admit-interval}")
    public void admitAll() {
        for (String id : queueService.findLiveScheduleIds()) {
            Long scheduleId = Long.valueOf(id);
            List<Participant> admitted = queueService.admit(scheduleId);
            if (!admitted.isEmpty()) {
                eventPublisher.publishEvent(new QueueAdmittedEvent(scheduleId, admitted));
            }
        }
        queueStreamService.broadcast();
    }
}
