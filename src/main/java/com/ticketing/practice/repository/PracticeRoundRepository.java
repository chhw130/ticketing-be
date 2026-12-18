package com.ticketing.practice.repository;

import com.ticketing.practice.domain.PracticeRound;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PracticeRoundRepository extends JpaRepository<PracticeRound, Long> {

    Optional<PracticeRound> findByScheduleId(Long scheduleId);

    @EntityGraph(attributePaths = "schedule")
    List<PracticeRound> findByScheduleTicketOpenAtAfter(LocalDateTime now);

    @EntityGraph(attributePaths = "schedule.concert")
    List<PracticeRound> findByScheduleTicketOpenAtAfterOrderByScheduleTicketOpenAtAsc(LocalDateTime now);

    // 한 연습에서 여러 좌석을 예매했으면 첫 예매를 결과로 본다
    @Query("""
            select new com.ticketing.practice.repository.PracticeResultRow(
                p.id, s.id, c.id, c.title, p.botCount, s.ticketOpenAt, p.queueRank, p.queueEnteredAt,
                seat.seatGrade, seat.sectionNo, seat.seatNumber, seat.price, r.createdAt,
                (select count(o) from Reservation o where o.schedule = s and o.status <> CANCELED and o.id <= r.id),
                (select count(o) from Reservation o where o.schedule = s and o.status <> CANCELED),
                (select count(t) from Seat t where t.schedule = s)
            )
            from PracticeRound p
            join p.schedule s
            left join s.concert c
            left join Reservation r on r.id = (
                select min(m.id) from Reservation m
                where m.schedule = s and m.member.id = :memberId and m.status <> CANCELED
            )
            left join r.seat seat
            where :id is null or p.id = :id
            order by p.id desc
            """)
    List<PracticeResultRow> findResults(@Param("memberId") Long memberId, @Param("id") Long id, Limit limit);
}
