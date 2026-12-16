package com.ticketing.queue.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.queue.config.QueueProperties;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.dto.QueueStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/**
 * 회차별 대기열. 모든 상태를 Redis에만 두어, 대기 중인 사람이 아무리 많아도 DB를 조회하지 않는다.
 * <ul>
 *   <li>waiting: 줄 선 사람 (점수 = 도착 순서)</li>
 *   <li>active: 입장 자리를 차지한 사람 (점수 = 자리를 넘길 시각)</li>
 *   <li>admitted: 예매할 수 있는 사람. 자리를 넘긴 뒤에도 남는다</li>
 *   <li>live: 줄이나 입장한 사람이 있는 회차 목록</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class QueueService {

    private static final String LIVE_KEY = "queue:live";
    private static final Duration ADMITTED_TTL = Duration.ofDays(1);

    private static final RedisScript<Long> ENTER_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/enter.lua"), Long.class);

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> ADMIT_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/admit.lua"), List.class);

    private final StringRedisTemplate redis;
    private final QueueProperties properties;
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
        Long order = redis.execute(
                ENTER_SCRIPT,
                keys(scheduleId),
                participant.key(),
                scheduleId.toString());
        return order > 0 ? OptionalLong.of(order) : OptionalLong.empty();
    }

    public QueueStatusResponse getStatus(Long scheduleId, Participant participant) {
        // 조회 사이에 입장하더라도 놓치지 않도록 대기 → 입장 순서로 확인한다
        Long rank = redis.opsForZSet().rank(key(scheduleId, "waiting"), participant.key());
        if (rank != null) {
            Long waitingCount = redis.opsForZSet().zCard(key(scheduleId, "waiting"));
            return QueueStatusResponse.waiting(rank + 1, Math.max(rank + 1, waitingCount));
        }
        return isAdmitted(scheduleId, participant) ? QueueStatusResponse.admitted() : QueueStatusResponse.notEntered();
    }

    public boolean isAdmitted(Long scheduleId, Participant participant) {
        return Boolean.TRUE.equals(redis.opsForSet().isMember(key(scheduleId, "admitted"), participant.key()));
    }

    /**
     * 자리를 비우고 나간다. 다시 예매하려면 줄을 새로 서야 한다.
     */
    public void leave(Long scheduleId, Participant participant) {
        redis.opsForZSet().remove(key(scheduleId, "active"), participant.key());
        redis.opsForSet().remove(key(scheduleId, "admitted"), participant.key());
    }

    /**
     * 빈자리만큼 앞에서부터 입장시키고, 이번에 입장한 사람을 반환한다.
     */
    @SuppressWarnings("unchecked")
    public List<Participant> admit(Long scheduleId) {
        long now = System.currentTimeMillis();

        String expiredAt = String.valueOf(now + properties.slotTtl().toMillis());
        String capacity = String.valueOf(properties.capacity());
        String admittedTtlSeconds = String.valueOf(ADMITTED_TTL.toSeconds());

        List<String> admitted = redis.execute(
                ADMIT_SCRIPT,
                keys(scheduleId),
                String.valueOf(now),
                expiredAt,
                capacity,
                scheduleId.toString(),
                admittedTtlSeconds);
        return admitted.stream().map(Participant::new).toList();
    }

    public Set<String> findLiveScheduleIds() {
        return redis.opsForSet().members(LIVE_KEY);
    }

    private List<String> keys(Long scheduleId) {
        return List.of(
                key(scheduleId, "waiting"), key(scheduleId, "active"), key(scheduleId, "sequence"),
                LIVE_KEY, key(scheduleId, "admitted"));
    }

    private String key(Long scheduleId, String name) {
        return "queue:" + scheduleId + ":" + name;
    }
}
