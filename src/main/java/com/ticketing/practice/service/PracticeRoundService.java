package com.ticketing.practice.service;

import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.domain.Seat;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.practice.domain.PracticeRound;
import com.ticketing.practice.dto.PracticeResultResponse;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.practice.repository.PracticeRoundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PracticeRoundService {

    private static final Duration DEFAULT_OPEN_DELAY = Duration.ofSeconds(30);
    private static final int HISTORY_SIZE = 20;

    private final ScheduleRepository scheduleRepository;
    private final SeatRepository seatRepository;
    private final PracticeRoundRepository practiceRoundRepository;
    private final MemberRepository memberRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public PracticeRoundResponse start(Long sourceScheduleId, int botCount, LocalDateTime openAt) {
        Schedule source = scheduleRepository.findById(sourceScheduleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND, "id=" + sourceScheduleId));

        Schedule schedule = scheduleRepository.save(
                Schedule.practiceOf(source, openAt != null ? openAt : LocalDateTime.now().plus(DEFAULT_OPEN_DELAY)));

        List<Seat> seats = seatRepository.findByScheduleIdOrderBySeatNumberAsc(sourceScheduleId).stream()
                .map(seat -> new Seat(schedule, seat.getSeatNumber(), seat.getSeatGrade(), seat.getPrice()))
                .toList();
        seatRepository.saveAll(seats);

        PracticeRound round = practiceRoundRepository.save(new PracticeRound(schedule, botCount));

        eventPublisher.publishEvent(
                new PracticeStartedEvent(schedule.getId(), schedule.getTicketOpenAt(), prepareBots(botCount)));

        return PracticeRoundResponse.from(round);
    }

    public List<PracticeStartedEvent> findUpcoming() {
        return practiceRoundRepository.findByScheduleTicketOpenAtAfter(LocalDateTime.now()).stream()
                .map(round -> new PracticeStartedEvent(
                        round.getSchedule().getId(),
                        round.getSchedule().getTicketOpenAt(),
                        findBotIds(round.getBotCount())))
                .toList();
    }

    public PracticeResultResponse findResult(Long memberId, Long id) {
        return practiceRoundRepository.findResults(memberId, id, Limit.of(1)).stream()
                .findFirst()
                .map(row -> PracticeResultResponse.of(row, LocalDateTime.now()))
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_ROUND_NOT_FOUND, "id=" + id));
    }

    public List<PracticeResultResponse> findRecentResults(Long memberId) {
        return practiceRoundRepository.findResults(memberId, null, Limit.of(HISTORY_SIZE)).stream()
                .map(row -> PracticeResultResponse.of(row, LocalDateTime.now()))
                .toList();
    }

    // 봇 회원은 연습마다 재사용하고 부족한 수만 새로 만든다
    private List<Long> prepareBots(int botCount) {
        List<Member> newBots = IntStream.rangeClosed(findBotIds(botCount).size() + 1, botCount)
                .mapToObj(i -> new Member("봇" + i, true))
                .toList();
        memberRepository.saveAll(newBots);
        return findBotIds(botCount);
    }

    private List<Long> findBotIds(int botCount) {
        return memberRepository.findByIsBotTrueOrderByIdAsc(Limit.of(botCount)).stream()
                .map(Member::getId)
                .toList();
    }
}
