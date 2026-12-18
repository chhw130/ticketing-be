package com.ticketing.practice.domain;

import java.util.concurrent.ThreadLocalRandom;

public final class BotTiming {

    private static final int MIN_ARRIVAL_MS = 200;
    private static final int MEAN_ARRIVAL_MS = 2000;
    private static final int MAX_ARRIVAL_MS = 10_000;

    private static final int MIN_REACTION_MS = 200;
    private static final int MAX_REACTION_MS = 1500;

    // 좌석을 잡은 뒤 예매를 확정하기까지 걸리는 시간
    private static final int MIN_CONFIRM_MS = 500;
    private static final int MAX_CONFIRM_MS = 2000;

    private BotTiming() {
    }

    /**
     * 오픈 후 줄을 서기까지. 대부분 금방 오고 일부만 늦게 오도록 지수분포를 쓴다.
     */
    public static long arrivalMs() {
        double exponential = -MEAN_ARRIVAL_MS * Math.log(1 - ThreadLocalRandom.current().nextDouble());
        return Math.min(MAX_ARRIVAL_MS, MIN_ARRIVAL_MS + (long) exponential);
    }

    public static long reactionMs() {
        return between(MIN_REACTION_MS, MAX_REACTION_MS);
    }

    public static long confirmMs() {
        return between(MIN_CONFIRM_MS, MAX_CONFIRM_MS);
    }

    private static long between(int minMs, int maxMs) {
        return ThreadLocalRandom.current().nextInt(minMs, maxMs + 1);
    }
}
