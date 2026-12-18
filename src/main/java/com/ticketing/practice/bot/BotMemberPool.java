package com.ticketing.practice.bot;

import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.IntStream;

/** 봇이 예매할 때 쓰는 회원. 봇 수만큼 만들지 않고 정해진 인원을 돌려 쓴다. */
@Component
@RequiredArgsConstructor
public class BotMemberPool {

    private static final int SIZE = 100;

    private final MemberRepository memberRepository;

    public void fill() {
        List<Member> newBots = IntStream.rangeClosed(findIds().size() + 1, SIZE)
                .mapToObj(i -> new Member("봇" + i, true))
                .toList();
        memberRepository.saveAll(newBots);
    }

    public List<Long> findIds() {
        return memberRepository.findByIsBotTrueOrderByIdAsc(Limit.of(SIZE)).stream()
                .map(Member::getId)
                .toList();
    }
}
