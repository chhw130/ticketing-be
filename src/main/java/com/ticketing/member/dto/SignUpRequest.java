package com.ticketing.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @Schema(description = "로그인 아이디")
        @NotBlank @Size(min = 4, max = 20)
        String loginId,

        @Schema(description = "비밀번호 (원문)")
        @NotBlank @Size(min = 8, max = 64)
        String password,

        @Schema(description = "닉네임")
        @NotBlank @Size(max = 15)
        String nickname
) {
}
