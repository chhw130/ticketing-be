package com.ticketing.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(description = "아이디")
        @NotBlank
        String loginId,

        @Schema(description = "비밀번호")
        @NotBlank
        String password
) {
}
