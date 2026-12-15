package com.ticketing.concert.controller;

import com.ticketing.concert.domain.ConcertStatus;
import com.ticketing.concert.dto.ConcertResponse;
import com.ticketing.concert.dto.ScheduleResponse;
import com.ticketing.concert.service.ConcertService;
import com.ticketing.concert.service.ScheduleService;
import com.ticketing.global.common.ApiResult;
import com.ticketing.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "공연", description = "공연 조회/등록/수정") // Swagger UI에서 API를 묶는 그룹 이름
@RestController
@RequestMapping("/api/concerts")
@RequiredArgsConstructor
public class ConcertController {

    private final ConcertService concertService;
    private final ScheduleService scheduleService;

    @Operation(summary = "공연 목록 조회", description = "공연상태로 거르고 검색어로 찾는다. 검색어가 있으면 잘 맞는 순서, 없으면 시작일이 늦은 순서다")
    @ApiResponse(responseCode = "200", description = "조건에 맞는 공연이 없으면 content가 빈 배열")
    @ApiResponse(responseCode = "400", description = "없는 공연상태이거나, page가 1보다 작거나, size가 1~100이 아니거나, 검색어가 100자를 넘음")
    @GetMapping
    public ApiResult<PageResponse<ConcertResponse>> search(
            @Parameter(description = "공연상태. 비우면 전체") @RequestParam(required = false) ConcertStatus status,
            @Parameter(description = "공연명, 장소, 지역에서 찾을 말") @RequestParam(required = false) @Size(max = 100) String keyword,
            @Parameter(description = "1부터 시작하는 페이지 번호") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "해당 페이지의 사이즈") @RequestParam(defaultValue = "8") @Min(8) @Max(100) int size) {
        return ApiResult.of("조회 성공", concertService.search(status, keyword, page, size));
    }

    @Operation(summary = "공연 상세 조회")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "404", description = "해당 id의 공연이 없음")
    @GetMapping("/{id}")
    public ApiResult<ConcertResponse> findById(@Parameter(description = "공연 id", example = "1") @PathVariable Long id) {
        return ApiResult.of("조회 성공", concertService.findById(id));
    }

    @Operation(summary = "공연의 회차 목록 조회", description = "그 공연의 회차를 시작 시각 순으로 돌려준다")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "404", description = "해당 id의 공연이 없음")
    @GetMapping("/{id}/schedules")
    public ApiResult<List<ScheduleResponse>> findSchedules(@Parameter(description = "공연 id", example = "1") @PathVariable Long id) {
        return ApiResult.of("조회 성공", scheduleService.findByConcertId(id));
    }
}
