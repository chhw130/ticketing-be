package com.ticketing.member.service;

import com.ticketing.member.domain.TestMember;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!loadtest")
public class FixedCurrentMember implements CurrentMember {

    @Override
    public Long getId() {
        return TestMember.ID;
    }
}
