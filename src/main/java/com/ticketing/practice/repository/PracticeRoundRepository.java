package com.ticketing.practice.repository;

import com.ticketing.practice.domain.PracticeRound;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeRoundRepository extends JpaRepository<PracticeRound, Long> {
}
