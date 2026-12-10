package com.ticketing.practice.service;

import java.time.LocalDateTime;
import java.util.List;

public record PracticeStartedEvent(Long scheduleId, LocalDateTime openAt, List<Long> botIds) {
}
