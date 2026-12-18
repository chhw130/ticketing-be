package com.ticketing.queue.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.queue.domain.Participant;
import com.ticketing.queue.dto.QueueState;
import com.ticketing.queue.repository.QueueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// 입장을 직접 호출해 확인하도록 스케줄러 주기를 길게 둔다
@SpringBootTest(properties = {"queue.capacity=3", "queue.slot-ttl=300ms", "queue.admit-interval=1h"})
@Import(TestcontainersConfig.class)
class QueueServiceTest {

    private static final Long SCHEDULE_ID = 999_999L;
    private static final Participant ME = Participant.ofMember(1L);

    @Autowired
    QueueService queueService;
    @Autowired
    QueueStore queueStore;
    @Autowired
    StringRedisTemplate redis;

    @BeforeEach
    void setUp() {
        redis.delete(redis.keys("queue:*"));
    }

    @Test
    void 도착한_순서대로_순번을_받고_다시_들어와도_유지된다() {
        enterBots(1, 4);
        assertThat(queueService.enter(SCHEDULE_ID, ME)).hasValue(5);
        enterBots(5, 6);

        assertThat(queueService.enter(SCHEDULE_ID, ME)).isEmpty();
        var status = queueService.getStatus(SCHEDULE_ID, ME);
        assertThat(status.state()).isEqualTo(QueueState.WAITING);
        assertThat(status.position()).isEqualTo(5);
        assertThat(status.waitingCount()).isEqualTo(7);
    }

    @Test
    void 정원까지만_앞에서부터_입장하고_나간_만큼_더_입장한다() {
        enterBots(1, 5);

        assertThat(queueStore.admit(SCHEDULE_ID)).extracting(Participant::key).containsExactly("bot:1", "bot:2", "bot:3");
        assertThat(queueStore.admit(SCHEDULE_ID)).isEmpty();

        queueService.leave(SCHEDULE_ID, Participant.ofBot(2));
        assertThat(queueStore.admit(SCHEDULE_ID)).extracting(Participant::key).containsExactly("bot:4");
    }

    @Test
    void 시간이_지나면_다음_사람이_들어오고_먼저_입장한_사람도_계속_예매할_수_있다() throws InterruptedException {
        queueService.enter(SCHEDULE_ID, ME);
        enterBots(1, 3);
        queueStore.admit(SCHEDULE_ID);

        Thread.sleep(350);

        assertThat(queueStore.admit(SCHEDULE_ID)).extracting(Participant::key).containsExactly("bot:3");
        assertThat(queueService.getStatus(SCHEDULE_ID, ME).state()).isEqualTo(QueueState.ADMITTED);
        assertThat(queueService.enter(SCHEDULE_ID, ME)).isEmpty();
    }

    @Test
    void 모두_나가면_관리_대상에서_빠진다() {
        queueService.enter(SCHEDULE_ID, ME);
        queueStore.admit(SCHEDULE_ID);
        assertThat(queueStore.findLiveScheduleIds()).containsExactly(SCHEDULE_ID.toString());

        queueService.leave(SCHEDULE_ID, ME);
        queueStore.admit(SCHEDULE_ID);

        assertThat(queueStore.findLiveScheduleIds()).isEmpty();
        assertThat(redis.keys("queue:*")).isEmpty();
    }

    private void enterBots(int from, int to) {
        List<Participant> bots = IntStream.rangeClosed(from, to).mapToObj(Participant::ofBot).toList();
        bots.forEach(bot -> queueService.enter(SCHEDULE_ID, bot));
    }
}
