package com.ticketing.queue.controller;

import com.ticketing.global.common.ApiResult;
import com.ticketing.member.service.CurrentMember;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.dto.QueueStatusResponse;
import com.ticketing.queue.service.QueueEntryService;
import com.ticketing.queue.service.QueueService;
import com.ticketing.queue.service.QueueStreamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "대기열")
@RestController
@RequestMapping("/api/schedules/{scheduleId}/queue")
@RequiredArgsConstructor
public class QueueController {

    private final QueueEntryService queueEntryService;
    private final QueueService queueService;
    private final QueueStreamService queueStreamService;
    private final CurrentMember currentMember;

    @Operation(summary = "대기열 진입", description = "이미 줄 서 있으면 순번을 유지한다")
    @ApiResponse(responseCode = "409", description = "오픈 전이거나 대기열을 쓰지 않는 회차")
    @PostMapping
    public ApiResult<QueueStatusResponse> enter(@PathVariable Long scheduleId) {
        return ApiResult.of("대기열 진입", queueEntryService.enter(scheduleId, currentMember.getId()));
    }

    @Operation(summary = "내 대기 상태 조회")
    @GetMapping
    public ApiResult<QueueStatusResponse> getStatus(@PathVariable Long scheduleId) {
        return ApiResult.of("조회 성공", queueService.getStatus(scheduleId, me()));
    }

    @Operation(summary = "대기 순번 실시간 수신 (SSE)", description = "1초마다 status 이벤트를 보낸다. 대기가 끝나면 연결을 닫는다")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@PathVariable Long scheduleId) {
        return ResponseEntity.ok()
                // 프록시(Next.js)가 압축하면 이벤트가 모였다가 한꺼번에 나가므로 변형을 막는다
                .cacheControl(CacheControl.noCache().noTransform())
                .body(queueStreamService.subscribe(scheduleId, me()));
    }

    private Participant me() {
        return Participant.ofMember(currentMember.getId());
    }
}
