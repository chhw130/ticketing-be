package com.ticketing.reservation.repository;

import com.ticketing.reservation.domain.Reservation;
import com.ticketing.reservation.domain.ReserveStatus;
import com.ticketing.reservation.dto.SectionStatusResponse;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByScheduleIdAndStatusNot(Long scheduleId, ReserveStatus status);

    // 예매 좌석이 살아있는지..
    boolean existsBySeatIdAndStatusNot(Long seatId, ReserveStatus status);

    @Query("select r.seat.id from Reservation r where r.schedule.id = :scheduleId and r.status <> CANCELED")
    Set<Long> findSoldSeatIds(@Param("scheduleId") Long scheduleId);

    @Query("""
            select r.seat.id from Reservation r
            where r.schedule.id = :scheduleId and r.seat.sectionNo = :sectionNo and r.status <> CANCELED
            """)
    Set<Long> findSoldSeatIds(@Param("scheduleId") Long scheduleId, @Param("sectionNo") int sectionNo);

    @Query("""
            select new com.ticketing.reservation.dto.SectionStatusResponse(
                s.sectionNo, s.seatGrade, s.price, count(s), count(r))
            from Seat s
            left join Reservation r on r.seat = s and r.status <> CANCELED
            where s.schedule.id = :scheduleId
            group by s.sectionNo, s.seatGrade, s.price
            order by s.sectionNo, s.price desc
            """)
    List<SectionStatusResponse> findSectionStatuses(@Param("scheduleId") Long scheduleId);

    @Query("""
            select s.id from Seat s
            where s.schedule.id = :scheduleId and s.seatNumber >= :fromNumber
              and not exists (select 1 from Reservation r where r.seat = s and r.status <> CANCELED)
            order by s.seatNumber
            """)
    List<Long> findAvailableSeatIds(
            @Param("scheduleId") Long scheduleId, @Param("fromNumber") int fromNumber, Limit limit);
}
