package com.ticketing.queue.repository;

import com.ticketing.queue.config.QueueProperties;
import com.ticketing.queue.domain.Participant;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * 회차별 대기열. 모든 상태를 Redis에만 두어, 대기 중인 사람이 아무리 많아도 DB를 조회하지 않는다.
 * <ul>
 *   <li>waiting: 줄 선 사람 (점수 = 도착 순서)</li>
 *   <li>admitted: 입장해 예매할 수 있는 사람 (점수 = 자리를 넘길 시각). 그 시각 전까지만 입장 정원을 차지하고, 지난 뒤에도 예매할 수 있다</li>
 *   <li>live: 줄이나 입장한 사람이 있는 회차 목록</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class QueueStore {

    private static final String LIVE_KEY = "queue:live";
    private static final Duration ADMITTED_TTL = Duration.ofDays(1);

    private static final RedisScript<Long> ENTER_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/enter.lua"), Long.class);

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> ADMIT_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/admit.lua"), List.class);

    private final StringRedisTemplate redis;
    private final QueueProperties properties;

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

    /** @return 0부터 센 대기 순번. 줄 서 있지 않으면 비어 있다 */
    public Optional<Long> findRank(Long scheduleId, Participant participant) {
        return Optional.ofNullable(redis.opsForZSet().rank(key(scheduleId, "waiting"), participant.key()));
    }

    public long countWaiting(Long scheduleId) {
        Long count = redis.opsForZSet().zCard(key(scheduleId, "waiting"));
        return count != null ? count : 0;
    }

    public boolean isAdmitted(Long scheduleId, Participant participant) {
        return redis.opsForZSet().score(key(scheduleId, "admitted"), participant.key()) != null;
    }

    public Set<String> findLiveScheduleIds() {
        return redis.opsForSet().members(LIVE_KEY);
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

    public void leave(Long scheduleId, Participant participant) {
        redis.opsForZSet().remove(key(scheduleId, "admitted"), participant.key());
    }

    private List<String> keys(Long scheduleId) {
        return List.of(key(scheduleId, "waiting"), key(scheduleId, "admitted"), key(scheduleId, "sequence"), LIVE_KEY);
    }

    private String key(Long scheduleId, String name) {
        return "queue:" + scheduleId + ":" + name;
    }
}
