package com.ticketing.queue.dto;

public enum QueueState {
    NOT_ENTERED, // 줄을 서지 않았거나 입장 시간이 끝남
    WAITING,
    ADMITTED
}
