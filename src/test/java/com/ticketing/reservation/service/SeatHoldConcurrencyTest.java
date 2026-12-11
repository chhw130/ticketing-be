package com.ticketing.reservation.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.queue.domain.Participant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfig.class)
class SeatHoldConcurrencyTest {

    @Autowired
    SeatHoldService seatHoldService;

    @Test
    void 백_명이_동시에_같은_좌석을_골라도_한_명만_선점한다() throws Exception {
        List<Callable<Boolean>> attempts = IntStream.rangeClosed(1, 100)
                .<Callable<Boolean>>mapToObj(i -> () -> seatHoldService.hold(999_997L, 999_997L, Participant.ofBot(i)))
                .toList();

        int succeeded = 0;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Boolean> result : executor.invokeAll(attempts)) {
                if (result.get()) succeeded++;
            }
        }

        assertThat(succeeded).isEqualTo(1);
    }
}
