package com.ticketing.concert.repository;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.ticketing.concert.domain.Concert;
import com.ticketing.concert.domain.ConcertStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;

import static com.ticketing.concert.domain.QConcert.concert;

@Repository
@RequiredArgsConstructor
public class ConcertQueryRepository {

    private final JPAQueryFactory queryFactory;

    /**
     * status와 title은 없으면(null) 조건에서 빠진다.
     */
    public Page<Concert> search(ConcertStatus status, String title, LocalDate today, Pageable pageable) {
        BooleanExpression[] conditions = {hasStatus(status, today), titleContains(title)};

        List<Concert> content = queryFactory.selectFrom(concert)
                .where(conditions)
                // 시작일이 같은 공연이 많아, id까지 정렬함.
                .orderBy(concert.startDate.desc(), concert.id.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        return PageableExecutionUtils.getPage(content, pageable, () ->
                queryFactory.select(concert.count()).from(concert).where(conditions).fetchOne());
    }

    private BooleanExpression hasStatus(ConcertStatus status, LocalDate date) {
        if (status == null) return null;
        return switch (status) {
            case UPCOMING -> concert.startDate.gt(date);
            case ONGOING -> concert.startDate.loe(date).and(concert.endDate.goe(date));
            case ENDED -> concert.endDate.lt(date);
        };
    }

    private BooleanExpression titleContains(String title) {
        return StringUtils.hasText(title) ? concert.title.contains(title.strip()) : null;
    }
}
