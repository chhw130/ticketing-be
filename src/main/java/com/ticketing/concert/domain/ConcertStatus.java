package com.ticketing.concert.domain;

import java.time.LocalDate;

/**
 * 공연 상태. 날이 바뀌면 달라지므로 저장하지 않고 공연 기간으로 판단한다.
 * 현재 kopis에서 받은 데이터의 공연 상태는 새벽 4시 기준으로 갱신되고 있음.
 */
public enum ConcertStatus {
    UPCOMING,
    ONGOING,
    ENDED;

    public static ConcertStatus of(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (today.isBefore(startDate)) return UPCOMING;
        return today.isAfter(endDate) ? ENDED : ONGOING;
    }
}
