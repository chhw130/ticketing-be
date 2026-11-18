package com.ticketing.auth.dto;

public record LoginResult(String accessToken, String refreshToken) {
}
