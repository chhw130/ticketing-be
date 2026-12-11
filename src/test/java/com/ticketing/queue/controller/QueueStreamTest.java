package com.ticketing.queue.controller;

import com.ticketing.TestcontainersConfig;
import com.ticketing.member.domain.TestMember;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.service.QueueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"queue.capacity=1", "queue.admit-interval=300ms"})
@Import(TestcontainersConfig.class)
@Timeout(20)
class QueueStreamTest {

    // 좌석이 하나도 없는 회차
    private static final Long SCHEDULE_ID = 999_998L;
    private static final Participant ME = Participant.ofMember(TestMember.ID);

    @LocalServerPort
    int port;
    @Autowired
    QueueService queueService;
    @Autowired
    StringRedisTemplate redis;

    @BeforeEach
    void setUp() {
        redis.delete(redis.keys("queue:*"));
    }

    @Test
    void 입장하면_입장_상태를_보내고_연결을_닫는다() throws Exception {
        queueService.enter(SCHEDULE_ID, ME);

        List<String> lines = readUntilClosed(line -> {});

        assertThat(lines).filteredOn(line -> line.startsWith("data:")).last().asString().contains("ADMITTED");
    }

    @Test
    void 매진된_회차도_차례가_올_때까지_기다렸다가_입장한다() throws Exception {
        Participant ahead = Participant.ofMember(999L);
        queueService.enter(SCHEDULE_ID, ahead);
        queueService.enter(SCHEDULE_ID, ME);

        List<String> lines = readUntilClosed(line -> {
            if (line.contains("WAITING")) queueService.leave(SCHEDULE_ID, ahead);
        });

        assertThat(lines).filteredOn(line -> line.startsWith("data:")).first().asString().contains("WAITING");
        assertThat(lines).filteredOn(line -> line.startsWith("data:")).last().asString().contains("ADMITTED");
    }

    private List<String> readUntilClosed(Consumer<String> onLine) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/schedules/" + SCHEDULE_ID + "/queue/stream")).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofLines()).body().peek(onLine).toList();
        }
    }
}
