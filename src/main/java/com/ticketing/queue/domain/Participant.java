package com.ticketing.queue.domain;

/** 대기열에 서는 주체. 봇은 회원 행 없이 번호만 가진다. */
public record Participant(String key) {

    private static final String BOT_PREFIX = "bot:";

    public static Participant ofMember(Long memberId) {
        return new Participant("member:" + memberId);
    }

    public static Participant ofBot(int number) {
        return new Participant(BOT_PREFIX + number);
    }

    public boolean isBot() {
        return key.startsWith(BOT_PREFIX);
    }
}
