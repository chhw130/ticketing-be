package com.ticketing.queue.service;

import com.ticketing.queue.dto.QueueState;
import com.ticketing.queue.dto.QueueStatusResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * 대기 중인 사람의 SSE 연결. 상태를 어떻게 구하는지는 모르고, 구독할 때 받은 함수로 매번 다시 구해 보낸다.
 * 대기가 끝나면 마지막 상태를 보내고 연결을 닫는다.
 */
@Slf4j
@Component
public class QueueStreamRegistry {

    private static final String STATUS_EVENT = "status";
    private static final long NO_TIMEOUT = 0L;

    private record Subscriber(Long scheduleId, Supplier<QueueStatusResponse> status, SseEmitter emitter, AtomicBoolean sending) {
    }

    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(Long scheduleId, Supplier<QueueStatusResponse> status) {
        SseEmitter emitter = new SseEmitter(NO_TIMEOUT);
        Subscriber subscriber = new Subscriber(scheduleId, status, emitter, new AtomicBoolean());
        emitter.onCompletion(() -> subscribers.remove(subscriber));
        emitter.onError(e -> subscribers.remove(subscriber));
        subscribers.add(subscriber);
        Thread.startVirtualThread(() -> send(subscriber));
        return emitter;
    }

    /**
     * 느린 연결이 스케줄러나 다른 사람을 막지 않도록 각자 별도 스레드에서 보낸다.
     */
    public void broadcast() {
        subscribers.forEach(subscriber -> Thread.startVirtualThread(() -> send(subscriber)));
    }

    private void send(Subscriber subscriber) {
        // 이전 전송이 아직 끝나지 않았으면(느린 연결) 이번 순번은 건너뛴다
        if (!subscriber.sending().compareAndSet(false, true)) {
            return;
        }
        SseEmitter emitter = subscriber.emitter();
        try {
            QueueStatusResponse status = subscriber.status().get();
            emitter.send(SseEmitter.event().name(STATUS_EVENT).data(status, MediaType.APPLICATION_JSON));
            if (status.state() != QueueState.WAITING) {
                emitter.complete();
            }
        } catch (IOException e) {
            // 브라우저가 연결을 끊었거나 이미 닫힌 연결
            subscribers.remove(subscriber);
        } catch (RuntimeException e) {
            log.warn("대기 순번 전송 실패: scheduleId={}, {}", subscriber.scheduleId(), e.toString());
        } finally {
            subscriber.sending().set(false);
        }
    }
}
