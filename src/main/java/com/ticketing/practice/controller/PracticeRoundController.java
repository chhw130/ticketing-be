package com.ticketing.practice.controller;

import com.ticketing.global.common.ApiResult;
import com.ticketing.member.service.CurrentMember;
import com.ticketing.practice.dto.PracticeResultResponse;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.practice.dto.PracticeStartRequest;
import com.ticketing.practice.dto.UpcomingPracticeResponse;
import com.ticketing.practice.service.PracticeRoundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "연습")
@RestController
@RequestMapping("/api/practice-rounds")
@RequiredArgsConstructor
public class PracticeRoundController {

    private final PracticeRoundService practiceRoundService;
    private final CurrentMember currentMember;

    @Operation(summary = "연습 시작", description = "빈 좌석 2,000석의 연습용 회차를 새로 만든다. openAt에 예매가 열리고, 비우면 30초 뒤에 열린다")
    @ApiResponse(responseCode = "201", description = "연습 생성")
    @ApiResponse(responseCode = "400", description = "봇 수가 1~50,000이 아니거나, 지난 시각이거나, 값 누락")
    @ApiResponse(responseCode = "404", description = "해당 id의 공연이 없음")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<PracticeRoundResponse> start(@Valid @RequestBody PracticeStartRequest request) {
        return ApiResult.of("연습 시작", 
                practiceRoundService.start(request.concertId(), request.botCount(), request.openAt()));
    }

    @Operation(summary = "최근 연습 기록", description = "최근 20판을 최신순으로 돌려준다")
    @GetMapping
    public ApiResult<List<PracticeResultResponse>> findRecentResults() {
        return ApiResult.of("조회 성공", practiceRoundService.findRecentResults(currentMember.getId()));
    }

    @Operation(summary = "오픈 예정 연습", description = "아직 열리지 않은 연습을 오픈이 빠른 순으로 돌려준다")
    @GetMapping("/upcoming")
    public ApiResult<List<UpcomingPracticeResponse>> findUpcoming() {
        return ApiResult.of("조회 성공", practiceRoundService.findUpcomingRounds());
    }

    @Operation(summary = "연습 결과", description = "오픈 전이면 SCHEDULED, 예매했으면 SUCCESS, 예매하지 못하고 매진됐으면 FAILED, 그 외에는 IN_PROGRESS")
    @ApiResponse(responseCode = "404", description = "해당 id의 연습이 없음")
    @GetMapping("/{id}")
    public ApiResult<PracticeResultResponse> findResult(@PathVariable Long id) {
        return ApiResult.of("조회 성공", practiceRoundService.findResult(currentMember.getId(), id));
    }
}
