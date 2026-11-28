package com.ticketing.auth.dto;

import com.ticketing.member.dto.MemberResponse;

public record LoginResult(String accessToken, String refreshToken, MemberResponse member) {
}
