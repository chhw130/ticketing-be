package com.ticketing.queue.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.dto.QueueStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class QueueEntryService {

    private final ScheduleRepository scheduleRepository;
    private final QueueService queueService;
    private final ApplicationEventPublisher eventPublisher;

    public QueueStatusResponse enter(Long scheduleId, Long memberId) {
        LocalDateTime now = LocalDateTime.now();
        Schedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND, "id=" + scheduleId));
        if (!schedule.isPractice()) throw new BusinessException(ErrorCode.QUEUE_NOT_USED);
        if (!schedule.isOpen(now)) throw new BusinessException(ErrorCode.TICKET_NOT_OPEN);

        Participant participant = Participant.ofMember(memberId);
        queueService.enter(scheduleId, participant).ifPresent(order ->
                eventPublisher.publishEvent(new QueueEnteredEvent(scheduleId, memberId, order, now)));
        return queueService.getStatus(scheduleId, participant);
    }
}
