package com.ticketing.reservation.repository;

import com.ticketing.queue.domain.Participant;
import com.ticketing.reservation.config.SeatHoldProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 예매를 확정하기 전까지 좌석을 잠시 잡아 둔다. 빠르게 걸러 주는 역할이고, 중복 예매는 DB가 최종으로 막는다.
 */
@Component
@RequiredArgsConstructor
public class SeatHoldStore {

    private static final String SEAT_KEY_PREFIX = "hold:seat:";

    private static final RedisScript<Long> HOLD_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/hold-seat.lua"), Long.class);
    private static final RedisScript<Long> RELEASE_SCRIPT =
            RedisScript.of(new ClassPathResource("redis/release-seat.lua"), Long.class);

    private final StringRedisTemplate redis;
    private final SeatHoldProperties properties;

    /** @return 다른 사람이 선점 중이면 false */
    public boolean hold(Long scheduleId, Long seatId, Participant participant) {
        Long held = redis.execute(
                HOLD_SCRIPT,
                List.of(seatKey(seatId), participantKey(scheduleId, participant)),
                participant.key(),
                seatId.toString(),
                String.valueOf(properties.ttl().toMillis()),
                SEAT_KEY_PREFIX);
        return held == 1;
    }

    public void release(Long scheduleId, Long seatId, Participant participant) {
        redis.execute(
                RELEASE_SCRIPT,
                List.of(seatKey(seatId), participantKey(scheduleId, participant)),
                participant.key(),
                seatId.toString());
    }

    public boolean isHeldBy(Long seatId, Participant participant) {
        return participant.key().equals(redis.opsForValue().get(seatKey(seatId)));
    }

    public Optional<Long> findHeldSeatId(Long scheduleId, Participant participant) {
        return Optional.ofNullable(redis.opsForValue().get(participantKey(scheduleId, participant))).map(Long::valueOf);
    }

    public long getRemainingMs(Long seatId) {
        return Math.max(0, redis.getExpire(seatKey(seatId), TimeUnit.MILLISECONDS));
    }

    /** 주어진 좌석 가운데 누군가 선점 중인 좌석 */
    public Set<Long> findHeldSeatIds(List<Long> seatIds) {
        if (seatIds.isEmpty()) return Set.of();

        List<String> holders = redis.opsForValue().multiGet(seatIds.stream().map(this::seatKey).toList());
        Set<Long> held = new HashSet<>();
        for (int i = 0; i < seatIds.size(); i++) {
            if (holders.get(i) != null) held.add(seatIds.get(i));
        }
        return held;
    }

    private String seatKey(Long seatId) {
        return SEAT_KEY_PREFIX + seatId;
    }

    private String participantKey(Long scheduleId, Participant participant) {
        return "hold:schedule:" + scheduleId + ":" + participant.key();
    }
}
