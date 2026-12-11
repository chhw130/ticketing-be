package com.ticketing.queue.service;

import com.ticketing.queue.domain.Participant;

import java.util.List;

public record QueueAdmittedEvent(Long scheduleId, List<Participant> participants) {
}
