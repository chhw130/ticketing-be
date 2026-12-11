package com.ticketing.queue.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("queue")
public record QueueProperties(int capacity, Duration admissionTtl, Duration admitInterval) {
}
