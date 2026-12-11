package com.ticketing.loadtest;

import com.ticketing.member.domain.TestMember;
import com.ticketing.member.service.CurrentMember;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 부하 측정에서만 헤더로 사용자를 구분한다. 누구든 남의 id를 쓸 수 있으므로 다른 환경에서는 켜지 않는다. */
@Component
@Profile("loadtest")
@RequiredArgsConstructor
public class HeaderCurrentMember implements CurrentMember {

    static final String HEADER = "X-Load-Test-Member";

    private final HttpServletRequest request;

    @Override
    public Long getId() {
        String memberId = request.getHeader(HEADER);
        return memberId == null ? TestMember.ID : Long.valueOf(memberId);
    }
}
