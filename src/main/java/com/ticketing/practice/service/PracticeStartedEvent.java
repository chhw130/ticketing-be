package com.ticketing.practice.service;

import java.time.LocalDateTime;

public record PracticeStartedEvent(Long scheduleId, LocalDateTime openAt, int botCount) {
}
