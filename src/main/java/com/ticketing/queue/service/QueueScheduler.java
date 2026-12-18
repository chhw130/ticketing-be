package com.ticketing.queue.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QueueScheduler {

    private final QueueService queueService;

    // TODO redis를 여러번 조회하지 않고 한번 조회로 대기열 상태 처리하기
    @Scheduled(fixedRateString = "${queue.admit-interval}")
    public void admitAll() {
        queueService.admitAll();
    }
}
