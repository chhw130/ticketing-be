package com.ticketing.concert.search;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import com.ticketing.concert.domain.Concert;
import com.ticketing.concert.domain.ConcertStatus;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.kopis.KopisSyncedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/** MySQL의 공연을 검색 인덱스에 맞춰 두고 검색한다. Elasticsearch가 멈춰도 다른 기능은 그대로 동작한다. */
@Slf4j
@Service
public class ConcertSearchService {

    private final ConcertSearchIndex index;
    private final ConcertRepository concertRepository;
    private final boolean enabled;
    private final ReentrantLock rebuildLock = new ReentrantLock();

    public ConcertSearchService(
            ConcertSearchIndex index, ConcertRepository concertRepository, @Value("${search.enabled}") boolean enabled) {
        this.index = index;
        this.concertRepository = concertRepository;
        this.enabled = enabled;
    }

    /** 검색할 수 없는 상태면 비어 있다. */
    public Optional<ConcertSearchResult> search(
            ConcertStatus status, String keyword, LocalDate today, int page, int size) {
        if (!enabled) return Optional.empty();
        try {
            return Optional.of(index.search(status, keyword, today, page, size));
        } catch (IOException | ElasticsearchException e) {
            log.warn("Elasticsearch 검색 실패. MySQL로 검색한다: {}", e.getMessage());
            return Optional.empty();
        }
    }

    // 서버가 꺼져 있던 동안 어긋난 내용도 시작할 때 맞춰진다
    @EventListener({ApplicationReadyEvent.class, KopisSyncedEvent.class})
    public void rebuildInBackground() {
        runInBackground(this::rebuild);
    }

    @TransactionalEventListener
    public void apply(ConcertChangedEvent event) {
        runInBackground(() -> {
            Optional<Concert> concert = concertRepository.findById(event.concertId());
            if (concert.isPresent()) index.save(event.concertId(), ConcertDocument.from(concert.get()));
            else index.delete(event.concertId());
        });
    }

    private void rebuild() throws IOException {
        rebuildLock.lock();
        try {
            var documents = concertRepository.findAll().stream()
                    .collect(Collectors.toMap(Concert::getId, ConcertDocument::from));
            index.replaceAll(documents);
            log.info("공연 검색 인덱스 갱신: {}건", documents.size());
        } finally {
            rebuildLock.unlock();
        }
    }

    private void runInBackground(IndexTask task) {
        if (!enabled) return;
        Thread.startVirtualThread(() -> {
            try {
                task.run();
            } catch (IOException | RuntimeException e) {
                log.warn("공연 검색 인덱스를 갱신하지 못했다. 다음 전체 갱신 때 맞춰진다: {}", e.getMessage());
            }
        });
    }

    private interface IndexTask {
        void run() throws IOException;
    }
}
