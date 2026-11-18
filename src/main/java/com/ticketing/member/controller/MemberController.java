package com.ticketing.member.controller;

import com.ticketing.member.service.MemberService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 회원가입은 auth(AuthController)로 옮겼다. 여기는 앞으로 내 정보 조회·수정 같은 회원 정보 API를 둔다
@Tag(name = "회원", description = "회원 정보")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
}
