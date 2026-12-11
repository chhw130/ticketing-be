package com.ticketing.kopis;

import com.ticketing.concert.domain.Genre;

import java.time.LocalDate;

/** KOPIS 공연을 우리 형식으로 바꾼 것 */
public record KopisConcert(
        String kopisId,
        String title,
        String venue,
        Genre genre,
        LocalDate startDate,
        LocalDate endDate,
        String area,
        String posterUrl
) {
}
