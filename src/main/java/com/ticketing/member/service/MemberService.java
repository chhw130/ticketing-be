package com.ticketing.member.service;

import com.ticketing.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 회원가입은 auth(AuthService)로 옮겼다. 여기는 앞으로 내 정보 조회·수정 같은 회원 정보 로직을 둔다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;
}
