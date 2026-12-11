package com.ticketing.reservation.dto;

/** 좌석 배치도에 보여 줄 좌석 상태. 저장하지 않고 예매 기록(DB)과 선점(Redis)으로 계산한다. */
public enum SeatDisplayStatus {
	AVAILABLE,
	HELD, // 누군가 선점 중
	SOLD
}
