package com.ticketing.reservation.dto;

import com.ticketing.concert.domain.SeatGrade;

/** 한 구역에 여러 등급이 섞여 있으면 등급마다 한 줄씩 나온다. */
public record SectionStatusResponse(
        int sectionNo,
        SeatGrade grade,
        Long price,
        Long totalCount,
        Long soldCount
) {
}
