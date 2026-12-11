package com.ticketing.practice.dto;

import com.ticketing.concert.domain.SeatGrade;
import com.ticketing.practice.repository.PracticeResultRow;

import java.time.Duration;
import java.time.LocalDateTime;

public record PracticeResultResponse(
        Long id,
        Long scheduleId,
        Long concertId,
        String concertTitle,
        int botCount,
        LocalDateTime ticketOpenAt,
        PracticeResultStatus status,
        Long totalSeats,
        QueueEntry queue, // 줄을 섰을 때만 있다
        ReservedSeat reserved // 예매에 성공했을 때만 있다
) {

    /**
     * @param rank      몇 번째로 줄을 섰는지
     * @param elapsedMs 오픈부터 줄을 서기까지 걸린 시간 (서버 시각 기준)
     */
    public record QueueEntry(Long rank, long elapsedMs) {
    }

    /**
     * @param elapsedMs 오픈부터 예매까지 걸린 시간 (서버 시각 기준)
     * @param order     이 연습에서 몇 번째로 예매했는지
     */
    public record ReservedSeat(
            SeatGrade grade, Integer sectionNo, Integer seatNumber, Long price, long elapsedMs, Long order) {
    }

    public static PracticeResultResponse of(PracticeResultRow row, LocalDateTime now) {
        return new PracticeResultResponse(
                row.id(),
                row.scheduleId(),
                row.concertId(),
                row.concertTitle(),
                row.botCount(),
                row.ticketOpenAt(),
                statusOf(row, now),
                row.totalSeats(),
                row.queueRank() == null ? null : new QueueEntry(
                        row.queueRank(),
                        Duration.between(row.ticketOpenAt(), row.queueEnteredAt()).toMillis()),
                row.reservedAt() == null ? null : new ReservedSeat(
                        row.seatGrade(),
                        row.sectionNo(),
                        row.seatNumber(),
                        row.price(),
                        Duration.between(row.ticketOpenAt(), row.reservedAt()).toMillis(),
                        row.reservedOrder()
                )
        );
    }

    private static PracticeResultStatus statusOf(PracticeResultRow row, LocalDateTime now) {
        if (row.reservedAt() != null) return PracticeResultStatus.SUCCESS;
        if (now.isBefore(row.ticketOpenAt())) return PracticeResultStatus.SCHEDULED;
        return row.soldCount() >= row.totalSeats() ? PracticeResultStatus.FAILED : PracticeResultStatus.IN_PROGRESS;
    }
}
