package com.ticketing.concert.search;

import java.util.List;

/** @param concertIds 검색어와 잘 맞는 순서 */
public record ConcertSearchResult(List<Long> concertIds, long total) {
}
