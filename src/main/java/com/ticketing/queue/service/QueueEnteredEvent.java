package com.ticketing.queue.service;

import java.time.LocalDateTime;

/** @param arrivalOrder 이 회차에 몇 번째로 줄을 섰는지 */
public record QueueEnteredEvent(Long scheduleId, Long memberId, long arrivalOrder, LocalDateTime enteredAt) {
}
