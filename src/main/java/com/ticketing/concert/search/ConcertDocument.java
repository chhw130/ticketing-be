package com.ticketing.concert.search;

import com.ticketing.concert.domain.Concert;

/** Elasticsearch에 넣는 공연. 검색과 필터에 쓰는 값만 담고, 화면에 보여 줄 내용은 MySQL에서 읽는다. */
public record ConcertDocument(String title, String venue, String area, String startDate, String endDate) {

    public static ConcertDocument from(Concert concert) {
        return new ConcertDocument(
                concert.getTitle(),
                concert.getVenue(),
                concert.getArea(),
                concert.getStartDate().toString(),
                concert.getEndDate().toString());
    }
}
