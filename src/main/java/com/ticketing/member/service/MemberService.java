package com.ticketing.member.service;

import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import com.ticketing.member.dto.MemberResponse;
import com.ticketing.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public MemberResponse signup(String loginId, String password, String nickname) {
        boolean hasId = memberRepository.existsByLoginId(loginId);
        if (hasId) {
            throw new BusinessException(ErrorCode.USER_DUPLICATE_ID, "user_ID" + loginId);
        }

        String encodePassword = passwordEncoder.encode(password);

        Member member = new Member(loginId, encodePassword, nickname);
        Member savedMember = memberRepository.save(member);

        return MemberResponse.from(savedMember);
    }


}
