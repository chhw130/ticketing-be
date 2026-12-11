package com.ticketing.reservation.controller;

import com.ticketing.global.common.ApiResult;
import com.ticketing.member.service.CurrentMember;
import com.ticketing.queue.domain.Participant;
import com.ticketing.reservation.dto.SeatHoldResponse;
import com.ticketing.reservation.service.TicketingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "예매")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {

    private final TicketingService ticketingService;
    private final CurrentMember currentMember;

    @Operation(summary = "좌석 선점", description = "한 번에 한 좌석만 선점한다. 다른 좌석을 선점하면 이전 좌석은 풀린다")
    @ApiResponse(responseCode = "409", description = "이미 선점·예매된 좌석이거나 오픈 전")
    @PostMapping("/seats/{seatId}/hold")
    public ApiResult<SeatHoldResponse> hold(@PathVariable Long seatId) {
        return ApiResult.of("좌석 선점", ticketingService.hold(me(), seatId));
    }

    @Operation(summary = "좌석 선점 취소")
    @DeleteMapping("/seats/{seatId}/hold")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseHold(@PathVariable Long seatId) {
        ticketingService.releaseHold(me(), seatId);
    }

    @Operation(summary = "내가 선점한 좌석 조회", description = "선점한 좌석이 없으면 data가 null")
    @GetMapping("/schedules/{scheduleId}/hold")
    public ApiResult<SeatHoldResponse> findHold(@PathVariable Long scheduleId) {
        return ApiResult.of("조회 성공", ticketingService.findHold(scheduleId, me()).orElse(null));
    }

    @Operation(summary = "예매 확정", description = "먼저 선점한 좌석만 예매할 수 있다")
    @ApiResponse(responseCode = "409", description = "선점하지 않았거나 선점 시간이 끝남")
    @PostMapping("/seats/{seatId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<Long> reserve(@PathVariable Long seatId) {
        return ApiResult.of("예약 성공", ticketingService.reserve(me(), currentMember.getId(), seatId));
    }

    private Participant me() {
        return Participant.ofMember(currentMember.getId());
    }
}
