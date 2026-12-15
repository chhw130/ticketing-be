package com.ticketing.concert.repository;

import com.ticketing.kopis.KopisConcert;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * KOPIS 공연 대량 저장. 이미 있는 공연은 id를 유지한 채 내용만 바꾼다.
 */
@Repository
@RequiredArgsConstructor
public class ConcertKopisRepository {

    private static final int BATCH_SIZE = 500;

    private static final String UPSERT = """
            insert into concert (kopis_id, title, venue, genre, start_date, end_date, area, poster_url, synced_at)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?)
            on duplicate key update
                title = values(title), venue = values(venue), genre = values(genre),
                start_date = values(start_date), end_date = values(end_date),
                area = values(area), poster_url = values(poster_url), synced_at = values(synced_at)
            """;

    private final JdbcTemplate jdbcTemplate;

    public void upsertAll(List<KopisConcert> concerts, LocalDateTime syncedAt) {
        jdbcTemplate.batchUpdate(UPSERT, concerts, BATCH_SIZE, (ps, concert) -> {
            ps.setString(1, concert.kopisId());
            ps.setString(2, concert.title());
            ps.setString(3, concert.venue());
            ps.setString(4, concert.genre().name());
            ps.setDate(5, Date.valueOf(concert.startDate()));
            ps.setDate(6, Date.valueOf(concert.endDate()));
            ps.setString(7, concert.area());
            ps.setString(8, concert.posterUrl());
            ps.setTimestamp(9, Timestamp.valueOf(syncedAt));
        });
    }
}
