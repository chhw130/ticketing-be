package com.ticketing.member.dto;

import com.ticketing.member.domain.Member;


public record MemberResponse(
        Long id,
        String loginId,
        String nickname,
        boolean isBot
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getLoginId(),
                member.getNickname(),
                member.isBot()
        );
    }
}
