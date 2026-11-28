package com.ticketing.auth.service;

import com.ticketing.auth.domain.RefreshToken;
import com.ticketing.auth.dto.LoginResult;
import com.ticketing.auth.dto.TokenResult;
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
    private final RefreshTokenRepository refreshTokenRepository;

    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;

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

        if (!passwordEncoder.matches(password, member.getPassword())) {
            throw new BusinessException(ErrorCode.USER_NOTFOUND);
        }

        String accessToken = jwtProvider.createAccessToken(member.getId());
        String refreshToken = jwtProvider.createRefreshToken();

        saveRefreshToken(member, refreshToken);

        return new LoginResult(accessToken, refreshToken, MemberResponse.from(member));
    }

    @Transactional
    public TokenResult refresh(String token) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        if (refreshToken.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        String newAccessToken = jwtProvider.createAccessToken(refreshToken.getMember().getId());
        String newRefreshToken = jwtProvider.createRefreshToken();

        refreshToken.rotate(newRefreshToken, LocalDateTime.now().plus(jwtProvider.getRefreshValidity()));

        return new TokenResult(newAccessToken, newRefreshToken);
    }

    @Transactional
    public void logout(String token) {
        refreshTokenRepository.deleteByToken(token);
    }

    private void saveRefreshToken(Member member, String token) {
        LocalDateTime expireAt = LocalDateTime.now().plus(jwtProvider.getRefreshValidity());

        refreshTokenRepository.findByMemberId(member.getId())
                .ifPresentOrElse(
                        refreshToken -> refreshToken.rotate(token, expireAt),
                        () -> refreshTokenRepository.save(new RefreshToken(member, token, expireAt))
                );
    }
}
