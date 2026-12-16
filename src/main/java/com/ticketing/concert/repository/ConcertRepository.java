package com.ticketing.concert.repository;

import com.ticketing.concert.domain.Concert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;


public interface ConcertRepository extends JpaRepository<Concert, Long> {

    @Query("select max(c.syncedAt) from Concert c")
    Optional<LocalDateTime> findLastSyncedAt();

    /**
     * 공연예정 중에서 무작위로 하나. 공연예정이 없으면 나머지 중에서 고른다.
     */
    @Query(value = "select * from concert order by start_date > :today desc, rand() limit 1", nativeQuery = true)
    Optional<Concert> findRandomUpcomingFirst(LocalDate today);


}
