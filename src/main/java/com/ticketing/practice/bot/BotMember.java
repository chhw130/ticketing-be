package com.ticketing.practice.bot;

import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 봇이 예매할 때 쓰는 회원. 예매에 회원이 필요할 뿐 봇끼리 구분할 일이 없어 한 명을 같이 쓴다. */
@Component
@RequiredArgsConstructor
public class BotMember {

    private final MemberRepository memberRepository;

    public void ensureExists() {
        if (memberRepository.findFirstByIsBotTrueOrderByIdAsc().isEmpty()) {
            memberRepository.save(new Member("봇", true));
        }
    }

    public Long getId() {
        return memberRepository.findFirstByIsBotTrueOrderByIdAsc().orElseThrow().getId();
    }
}
