package com.ticketing.member.repository;

import com.ticketing.member.domain.Member;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {

    List<Member> findByIsBotTrueOrderByIdAsc(Limit limit);
}
