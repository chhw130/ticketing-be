package com.ticketing.member.controller;

import com.ticketing.global.common.ApiResult;
import com.ticketing.member.dto.MemberResponse;
import com.ticketing.member.dto.SignUpRequest;
import com.ticketing.member.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원", description = "회원가입")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "회원가입")
    @ApiResponse(responseCode = "201", description = "가입 성공")
    @PostMapping
    public ResponseEntity<ApiResult<MemberResponse>> signup(@Valid @RequestBody SignUpRequest signUpRequest) {
        MemberResponse member = memberService.signup(signUpRequest.loginId(), signUpRequest.password(), signUpRequest.nickname());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResult.of("가입 성공", member));
    }
}
