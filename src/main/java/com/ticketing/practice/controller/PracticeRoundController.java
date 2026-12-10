package com.ticketing.practice.controller;

import com.ticketing.global.common.ApiResult;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.practice.dto.PracticeStartRequest;
import com.ticketing.practice.service.PracticeRoundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "연습")
@RestController
@RequestMapping("/api/practice-rounds")
@RequiredArgsConstructor
public class PracticeRoundController {

    private final PracticeRoundService practiceRoundService;

    @Operation(summary = "연습 시작", description = "고른 회차를 본떠 빈 좌석의 새 회차를 만든다. 30초 뒤에 예매가 열린다")
    @ApiResponse(responseCode = "201", description = "연습 생성")
    @ApiResponse(responseCode = "400", description = "봇 수가 1~500이 아니거나 값 누락")
    @ApiResponse(responseCode = "404", description = "해당 id의 회차가 없음")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<PracticeRoundResponse> start(@Valid @RequestBody PracticeStartRequest request) {
        return ApiResult.of("연습 시작", practiceRoundService.start(request.scheduleId(), request.botCount()));
    }
}
