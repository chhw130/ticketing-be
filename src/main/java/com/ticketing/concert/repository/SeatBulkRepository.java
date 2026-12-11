package com.ticketing.concert.repository;

import com.ticketing.concert.domain.Seat;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 좌석 대량 저장. IDENTITY 키를 쓰는 엔티티는 Hibernate가 INSERT를 묶지 못해 JDBC로 직접 넣는다.
 */
@Repository
@RequiredArgsConstructor
public class SeatBulkRepository {

    private static final int BATCH_SIZE = 1000;

    private final JdbcTemplate jdbcTemplate;

    public void insertAll(List<Seat> seats) {
        jdbcTemplate.batchUpdate(
                "insert into seat (schedule_id, section_no, seat_number, seat_grade, price) values (?, ?, ?, ?, ?)",
                seats,
                BATCH_SIZE,
                (ps, seat) -> {
                    ps.setLong(1, seat.getSchedule().getId());
                    ps.setInt(2, seat.getSectionNo());
                    ps.setInt(3, seat.getSeatNumber());
                    ps.setString(4, seat.getSeatGrade().name());
                    ps.setLong(5, seat.getPrice());
                });
    }
}
