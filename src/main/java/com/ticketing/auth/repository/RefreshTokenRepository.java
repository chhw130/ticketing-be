package com.ticketing.auth.repository;

import com.ticketing.auth.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // member 필드 안의 id로 찾는다 (findByConcertId와 같은 규칙). 처음 로그인하면 없으므로 Optional
    Optional<RefreshToken> findByMemberId(Long memberId);
}
