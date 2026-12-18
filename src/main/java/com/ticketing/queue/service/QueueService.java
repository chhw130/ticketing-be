package com.ticketing.queue.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.dto.QueueStatusResponse;
import com.ticketing.queue.repository.QueueStore;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 대기열의 입구. 줄 서기, 상태 조회, 순번 구독, 입장 처리를 맡고 Redis({@link QueueStore})와 SSE({@link QueueStreamRegistry})는 이 클래스만 부른다.
 */
@Service
@RequiredArgsConstructor
public class QueueService {

    private final QueueStore queueStore;
    private final QueueStreamRegistry streamRegistry;
    private final ScheduleRepository scheduleRepository;
    private final ApplicationEventPublisher eventPublisher;

    public QueueStatusResponse enterMember(Long scheduleId, Long memberId) {
        LocalDateTime now = LocalDateTime.now();
        Schedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND, "id=" + scheduleId));
        if (!schedule.isPractice()) throw new BusinessException(ErrorCode.QUEUE_NOT_USED);
        if (!schedule.isOpen(now)) throw new BusinessException(ErrorCode.TICKET_NOT_OPEN);

        Participant participant = Participant.ofMember(memberId);
        enter(scheduleId, participant).ifPresent(order ->
                eventPublisher.publishEvent(new QueueEnteredEvent(scheduleId, memberId, order, now)));
        return getStatus(scheduleId, participant);
    }

    /**
     * 새로 줄을 섰으면 도착 순서를 반환한다. 이미 줄 서 있거나 입장한 상태면 자리를 유지하고 비어 있는 값을 반환한다.
     */
    public OptionalLong enter(Long scheduleId, Participant participant) {
        return queueStore.enter(scheduleId, participant);
    }

    public QueueStatusResponse getStatus(Long scheduleId, Participant participant) {
        // 조회 사이에 입장하더라도 놓치지 않도록 대기 → 입장 순서로 확인한다
        Optional<Long> rank = queueStore.findRank(scheduleId, participant);
        if (rank.isPresent()) {
            long position = rank.get() + 1;
            return QueueStatusResponse.waiting(position, Math.max(position, queueStore.countWaiting(scheduleId)));
        }
        return isAdmitted(scheduleId, participant) ? QueueStatusResponse.admitted() : QueueStatusResponse.notEntered();
    }

    public SseEmitter subscribe(Long scheduleId, Participant participant) {
        return streamRegistry.subscribe(scheduleId, () -> getStatus(scheduleId, participant));
    }

    public boolean isAdmitted(Long scheduleId, Participant participant) {
        return queueStore.isAdmitted(scheduleId, participant);
    }

    public void leave(Long scheduleId, Participant participant) {
        queueStore.leave(scheduleId, participant);
    }

    /**
     * 줄이 있는 모든 회차에서 빈자리만큼 입장시키고, 대기 중인 사람에게 새 순번을 보낸다.
     */
    public void admitAll() {
        for (String id : queueStore.findLiveScheduleIds()) {
            Long scheduleId = Long.valueOf(id);
            List<Participant> admitted = queueStore.admit(scheduleId);
            if (!admitted.isEmpty()) {
                eventPublisher.publishEvent(new QueueAdmittedEvent(scheduleId, admitted));
            }
        }
        streamRegistry.broadcast();
    }
}
