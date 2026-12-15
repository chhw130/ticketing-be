package com.ticketing.kopis;

import com.ticketing.concert.repository.ConcertKopisRepository;
import com.ticketing.concert.repository.ConcertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * KOPIS 공연을 하루에 한 번 우리 DB로 가져온다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KopisSyncService {

    private final KopisProperties properties;
    private final KopisClient kopisClient;
    private final ConcertRepository concertRepository;
    private final ConcertKopisRepository concertKopisRepository;
    private final TransactionTemplate transactionTemplate;
    private final ApplicationEventPublisher eventPublisher;

    private final AtomicBoolean running = new AtomicBoolean();

    // 새벽에 서버가 꺼져 있었을 수 있어 시작할 때도 확인한다.
    // 스케줄러 스레드를 대기열과 함께 쓰므로, 오래 걸리는 동기화는 별도 스레드에서 돌린다
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 0 4 * * *")
    public void syncInBackground() {
        if (!StringUtils.hasText(properties.serviceKey())) return;
        Thread.startVirtualThread(this::syncIfStale);
    }

    private void syncIfStale() {
        if (!running.compareAndSet(false, true)) return;
        try {
            LocalDate today = LocalDate.now();
            boolean syncedToday = concertRepository.findLastSyncedAt()
                    .filter(syncedAt -> !syncedAt.toLocalDate().isBefore(today))
                    .isPresent();
            if (!syncedToday) sync(today);
        } catch (RuntimeException e) {
            log.warn("KOPIS 동기화 실패. 기존 공연을 그대로 쓴다: {}", e.getMessage());
        } finally {
            running.set(false);
        }
    }

    /**
     * 모두 받은 뒤에 한 번에 저장해서, 중간에 실패하면 일부만 바뀌는 일이 없게 한다.
     */
    void sync(LocalDate today) {
        List<KopisConcert> concerts = kopisClient.fetchAll(
                today.minusDays(properties.pastDays()), today.plusDays(properties.futureDays()));
        transactionTemplate.executeWithoutResult(status ->
                concertKopisRepository.upsertAll(concerts, LocalDateTime.now()));
        eventPublisher.publishEvent(new KopisSyncedEvent());
        log.info("KOPIS 동기화 완료: {}건", concerts.size());
    }
}
