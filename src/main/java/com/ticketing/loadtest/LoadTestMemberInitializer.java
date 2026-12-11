package com.ticketing.loadtest;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.LongStream;

/** k6 가상 사용자가 쓸 회원. 가상 사용자 n번은 회원 100000 + n번이다. */
@Component
@Profile("loadtest")
@RequiredArgsConstructor
public class LoadTestMemberInitializer {

    private static final long FIRST_ID = 100_001;
    private static final int MEMBER_COUNT = 10_000;

    private final JdbcTemplate jdbcTemplate;

    // 샘플 데이터는 회원이 하나도 없을 때만 들어가므로, 그다음에 실행되는 시점을 쓴다
    @EventListener(ApplicationReadyEvent.class)
    public void insertMembers() {
        List<Object[]> rows = LongStream.range(FIRST_ID, FIRST_ID + MEMBER_COUNT)
                .mapToObj(id -> new Object[]{id, "k6-" + id})
                .toList();
        jdbcTemplate.batchUpdate(
                "insert ignore into member (id, nickname, is_bot, created_at) values (?, ?, false, now(6))", rows);
    }
}
