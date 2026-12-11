package com.ticketing.queue.dto;

/**
 * @param position     대기 순번 (WAITING일 때만)
 * @param waitingCount 지금 줄 서 있는 전체 인원 (WAITING일 때만)
 */
public record QueueStatusResponse(QueueState state, Long position, Long waitingCount) {

    public static QueueStatusResponse notEntered() {
        return new QueueStatusResponse(QueueState.NOT_ENTERED, null, null);
    }

    public static QueueStatusResponse waiting(long position, long waitingCount) {
        return new QueueStatusResponse(QueueState.WAITING, position, waitingCount);
    }

    public static QueueStatusResponse admitted() {
        return new QueueStatusResponse(QueueState.ADMITTED, null, null);
    }
}
