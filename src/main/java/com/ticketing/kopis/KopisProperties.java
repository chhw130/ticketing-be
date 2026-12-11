package com.ticketing.kopis;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param pastDays   오늘보다 며칠 전 공연까지 가져올지
 * @param futureDays 오늘보다 며칠 뒤 공연까지 가져올지
 */
@ConfigurationProperties("kopis")
public record KopisProperties(String baseUrl, String serviceKey, int pastDays, int futureDays) {
}
