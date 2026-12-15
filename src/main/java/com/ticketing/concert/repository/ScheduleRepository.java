package com.ticketing.concert.repository;

import com.ticketing.concert.domain.Schedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {

    @Query("select s.schedule from Seat s where s.id = :seatId")
    Optional<Schedule> findBySeatId(@Param("seatId") Long seatId);

    // → select s from Schedule s where s.concert.id = ?1 and s.practice = false order by s.startAt asc
    List<Schedule> findByConcertIdAndPracticeFalseOrderByStartAtAsc(Long concertId);
}
