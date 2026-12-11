package com.ticketing.queue.service;

import com.ticketing.queue.config.QueueProperties;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.dto.QueueStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.RedisZSetCommands.ZAddArgs;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/**
 * 회차별 대기열. 모든 상태를 Redis에만 두어, 대기 중인 사람이 아무리 많아도 DB를 조회하지 않는다.
 * <ul>
 *   <li>waiting: 줄 선 사람 (점수 = 도착 순서)</li>
 *   <li>active: 입장한 사람 (점수 = 입장 만료 시각)</li>
 *   <li>live: 줄이나 입장한 사람이 있는 회차 목록</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class QueueService {

    private static final String LIVE_KEY = "queue:live";

    private static final RedisScript<Long> ENTER_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/enter.lua"), Long.class);

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> ADMIT_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/admit.lua"), List.class);

    private final StringRedisTemplate redis;
    private final QueueProperties properties;

    /** 새로 줄을 섰으면 도착 순서를 반환한다. 이미 줄 서 있거나 입장한 상태면 자리를 유지하고 비어 있는 값을 반환한다. */
    public OptionalLong enter(Long scheduleId, Participant participant) {
        Long order = redis.execute(
                ENTER_SCRIPT,
                keys(scheduleId),
                String.valueOf(System.currentTimeMillis()),
                participant.key(),
                scheduleId.toString());
        return order > 0 ? OptionalLong.of(order) : OptionalLong.empty();
    }

    public QueueStatusResponse getStatus(Long scheduleId, Participant participant) {
        // 조회 사이에 입장하더라도 놓치지 않도록 대기 → 입장 순서로 확인한다
        Long rank = redis.opsForZSet().rank(waitingKey(scheduleId), participant.key());
        if (rank != null) {
            Long waitingCount = redis.opsForZSet().zCard(waitingKey(scheduleId));
            return QueueStatusResponse.waiting(rank + 1, Math.max(rank + 1, waitingCount));
        }
        long remainingMs = remainingMs(scheduleId, participant);
        return remainingMs > 0 ? QueueStatusResponse.admitted(remainingMs) : QueueStatusResponse.notEntered();
    }

    public boolean isAdmitted(Long scheduleId, Participant participant) {
        return remainingMs(scheduleId, participant) > 0;
    }

    /** 입장해 있는 사람의 남은 시간을 처음부터 다시 센다. */
    public void renewAdmission(Long scheduleId, Participant participant) {
        renewAdmission(scheduleId, participant, properties.admissionTtl());
    }

    public void renewAdmission(Long scheduleId, Participant participant, Duration ttl) {
        redis.execute((RedisCallback<Boolean>) connection -> connection.zSetCommands().zAdd(
                activeKey(scheduleId).getBytes(StandardCharsets.UTF_8),
                System.currentTimeMillis() + ttl.toMillis(),
                participant.key().getBytes(StandardCharsets.UTF_8),
                ZAddArgs.ifExists()));
    }

    /** 입장 자리를 비운다. */
    public void leave(Long scheduleId, Participant participant) {
        redis.opsForZSet().remove(activeKey(scheduleId), participant.key());
    }

    /** 빈자리만큼 앞에서부터 입장시키고, 이번에 입장한 사람을 반환한다. */
    @SuppressWarnings("unchecked")
    public List<Participant> admit(Long scheduleId) {
        long now = System.currentTimeMillis();
        List<String> admitted = redis.execute(
                ADMIT_SCRIPT,
                keys(scheduleId),
                String.valueOf(now),
                String.valueOf(now + properties.admissionTtl().toMillis()),
                String.valueOf(properties.capacity()),
                scheduleId.toString());
        return admitted.stream().map(Participant::new).toList();
    }

    public Set<String> findLiveScheduleIds() {
        return redis.opsForSet().members(LIVE_KEY);
    }

    private long remainingMs(Long scheduleId, Participant participant) {
        Double expiresAt = redis.opsForZSet().score(activeKey(scheduleId), participant.key());
        return expiresAt == null ? 0 : Math.max(0, expiresAt.longValue() - System.currentTimeMillis());
    }

    private List<String> keys(Long scheduleId) {
        return List.of(waitingKey(scheduleId), activeKey(scheduleId), sequenceKey(scheduleId), LIVE_KEY);
    }

    private String waitingKey(Long scheduleId) {
        return "queue:" + scheduleId + ":waiting";
    }

    private String activeKey(Long scheduleId) {
        return "queue:" + scheduleId + ":active";
    }

    private String sequenceKey(Long scheduleId) {
        return "queue:" + scheduleId + ":sequence";
    }
}
