package com.ticketing.auth.dto;

public record LoginRequest(
        String loginId,
        String password
) {
}
