package com.ticketing.practice.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.domain.Seat;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.practice.domain.PracticeRound;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.practice.repository.PracticeRoundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PracticeRoundService {

    // 연습을 시작하고 예매가 열리기까지의 시간 (카운트다운)
    private static final Duration OPEN_DELAY = Duration.ofSeconds(30);

    private final ScheduleRepository scheduleRepository;
    private final SeatRepository seatRepository;
    private final PracticeRoundRepository practiceRoundRepository;

    // 회차·좌석·연습을 한 트랜잭션으로 만든다. 중간에 실패하면 좌석 없는 회차가 남지 않고 전부 취소된다
    @Transactional
    public PracticeRoundResponse start(Long sourceScheduleId, int botCount) {
        Schedule source = scheduleRepository.findById(sourceScheduleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND, "id=" + sourceScheduleId));

        Schedule schedule = scheduleRepository.save(
                Schedule.practiceOf(source, LocalDateTime.now().plus(OPEN_DELAY)));

        // 좌석 번호·등급·가격만 복사한다. 예매는 옛 좌석에 달려 있으니 새 좌석은 모두 비어 있다
        List<Seat> seats = seatRepository.findByScheduleIdOrderBySeatNumberAsc(sourceScheduleId).stream()
                .map(seat -> new Seat(schedule, seat.getSeatNumber(), seat.getSeatGrade(), seat.getPrice()))
                .toList();
        seatRepository.saveAll(seats);

        return PracticeRoundResponse.from(practiceRoundRepository.save(new PracticeRound(schedule, botCount)));
    }
}
