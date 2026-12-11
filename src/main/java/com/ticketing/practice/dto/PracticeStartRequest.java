package com.ticketing.practice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record PracticeStartRequest(
        @Schema(description = "연습할 회차 id. 이 회차의 좌석 구성을 그대로 복사한다", example = "15")
        @NotNull Long scheduleId,

        @Schema(description = "경쟁할 봇 수 (1~500)", example = "10")
        @NotNull @Min(1) @Max(500) Integer botCount,

        @Schema(description = "예매가 열리는 시각. 비우면 30초 뒤에 열린다", example = "2027-01-01T20:00", nullable = true)
        @Future LocalDateTime openAt
) {
}
