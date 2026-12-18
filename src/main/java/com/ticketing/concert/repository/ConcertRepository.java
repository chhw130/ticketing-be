package com.ticketing.concert.repository;

import com.ticketing.concert.domain.Concert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;


public interface ConcertRepository extends JpaRepository<Concert, Long> {

    @Query("select max(c.syncedAt) from Concert c")
    Optional<LocalDateTime> findLastSyncedAt();
}
