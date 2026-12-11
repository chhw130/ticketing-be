package com.ticketing.reservation.controller;

import com.ticketing.global.common.ApiResult;
import com.ticketing.member.domain.TestMember;
import com.ticketing.reservation.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "예매")
@RestController
@RequestMapping("/api/seats")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @Operation(summary = "좌석 예매")
    @PostMapping("/{seatId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<Long> reserve(@PathVariable Long seatId) {
        return ApiResult.of("예약 성공", reservationService.reserve(TestMember.ID, seatId));
    }
}
