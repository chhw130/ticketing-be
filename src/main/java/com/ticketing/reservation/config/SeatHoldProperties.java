package com.ticketing.reservation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("seat-hold")
public record SeatHoldProperties(Duration ttl) {
}
