package com.ticketing.auth.service;

import com.ticketing.auth.domain.RefreshToken;
import com.ticketing.auth.dto.LoginResult;
import com.ticketing.auth.repository.RefreshTokenRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.global.security.JwtProvider;
import com.ticketing.member.domain.Member;
import com.ticketing.member.dto.MemberResponse;
import com.ticketing.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository refreshTokenRepository;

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

    @Transactional
    public LoginResult login(String loginId, String password) {
        Member member = memberRepository.findByLoginId(loginId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOTFOUND));

        // 두 번째 인자는 가입 때 저장한 DB 해시 (matches가 그 안의 salt로 입력값을 다시 해시해서 비교)
        if (!passwordEncoder.matches(password, member.getPassword())) {
            throw new BusinessException(ErrorCode.USER_NOTFOUND);
        }

        String accessToken = jwtProvider.createAccessToken(member.getId());
        String refreshToken = jwtProvider.createRefreshToken(member.getId());

        saveRefreshToken(member, refreshToken);

        return new LoginResult(accessToken, refreshToken);
    }

    private void saveRefreshToken(Member member, String token) {
        LocalDateTime expireAt = LocalDateTime.now().plus(jwtProvider.getRefreshValidity());

        refreshTokenRepository.findByMemberId(member.getId())
                .ifPresentOrElse(
                        refreshToken -> {
                            refreshToken.rotate(token, expireAt);
                            refreshTokenRepository.save(refreshToken);
                        },
                        () -> refreshTokenRepository.save(new RefreshToken(member, token, expireAt))
                );
    }
}
