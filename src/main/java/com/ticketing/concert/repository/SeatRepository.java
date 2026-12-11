package com.ticketing.concert.repository;

import com.ticketing.concert.domain.Seat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByScheduleIdOrderBySeatNumberAsc(Long scheduleId);

    List<Seat> findByScheduleIdAndSectionNoOrderBySeatNumberAsc(Long scheduleId, int sectionNo);

    int countByScheduleId(Long scheduleId);

    // 비관적 락 (SELECT ... FOR UPDATE). 트랜잭션이 끝날 때까지 이 좌석 행을 잠가서,
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.id = :id")
    Optional<Seat> findByIdForUpdate(@Param("id") Long id);
}
