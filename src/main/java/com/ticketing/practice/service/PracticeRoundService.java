package com.ticketing.practice.service;

import com.ticketing.concert.domain.Concert;
import com.ticketing.concert.domain.Schedule;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.repository.ScheduleRepository;
import com.ticketing.concert.repository.SeatBulkRepository;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import com.ticketing.member.domain.Member;
import com.ticketing.member.repository.MemberRepository;
import com.ticketing.practice.domain.PracticeRound;
import com.ticketing.practice.domain.PracticeSeatPlan;
import com.ticketing.practice.dto.PracticeResultResponse;
import com.ticketing.practice.dto.PracticeRoundResponse;
import com.ticketing.practice.dto.UpcomingPracticeResponse;
import com.ticketing.practice.repository.PracticeRoundRepository;
import lombok.RequiredArgsConstructor;
import com.ticketing.queue.service.QueueEnteredEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PracticeRoundService {

    private static final Duration DEFAULT_OPEN_DELAY = Duration.ofSeconds(30);
    private static final int HISTORY_SIZE = 20;
    private static final int BOT_MEMBER_POOL_SIZE = 100;

    private final ConcertRepository concertRepository;
    private final ScheduleRepository scheduleRepository;
    private final SeatBulkRepository seatBulkRepository;
    private final PracticeRoundRepository practiceRoundRepository;
    private final MemberRepository memberRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** @param concertId null이면 공연을 무작위로 정한다 */
    @Transactional
    public PracticeRoundResponse start(Long concertId, int botCount, LocalDateTime openAt) {
        Concert concert = (concertId != null
                ? concertRepository.findById(concertId)
                : concertRepository.findRandomUpcomingFirst(LocalDate.now()))
                .orElseThrow(() -> new BusinessException(ErrorCode.CONCERT_NOT_FOUND, "id=" + concertId));

        Schedule schedule = scheduleRepository.save(
                Schedule.practiceOf(concert, openAt != null ? openAt : LocalDateTime.now().plus(DEFAULT_OPEN_DELAY)));

        ensureBotMembers();
        seatBulkRepository.insertAll(PracticeSeatPlan.createSeats(schedule));

        PracticeRound round = practiceRoundRepository.save(new PracticeRound(schedule, botCount));

        eventPublisher.publishEvent(
                new PracticeStartedEvent(schedule.getId(), schedule.getTicketOpenAt(), botCount));

        return PracticeRoundResponse.from(round);
    }

    public List<PracticeStartedEvent> findUpcoming() {
        return practiceRoundRepository.findByScheduleTicketOpenAtAfter(LocalDateTime.now()).stream()
                .map(round -> new PracticeStartedEvent(
                        round.getSchedule().getId(),
                        round.getSchedule().getTicketOpenAt(),
                        round.getBotCount()))
                .toList();
    }

    public List<UpcomingPracticeResponse> findUpcomingRounds() {
        LocalDateTime now = LocalDateTime.now();
        return practiceRoundRepository.findByScheduleTicketOpenAtAfterOrderByScheduleTicketOpenAtAsc(now).stream()
                .map(round -> UpcomingPracticeResponse.of(round, now))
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

    @EventListener
    @Transactional
    public void recordQueueEntry(QueueEnteredEvent event) {
        practiceRoundRepository.findByScheduleId(event.scheduleId())
                .ifPresent(round -> round.recordQueueEntry(event.arrivalOrder(), event.enteredAt()));
    }

    /** 입장한 봇이 예매할 때 쓰는 회원. 봇 수만큼 만들지 않고 정해진 인원을 돌려 쓴다. */
    public List<Long> findBotMemberIds() {
        return memberRepository.findByIsBotTrueOrderByIdAsc(Limit.of(BOT_MEMBER_POOL_SIZE)).stream()
                .map(Member::getId)
                .toList();
    }

    private void ensureBotMembers() {
        List<Member> newBots = IntStream.rangeClosed(findBotMemberIds().size() + 1, BOT_MEMBER_POOL_SIZE)
                .mapToObj(i -> new Member("봇" + i, true))
                .toList();
        memberRepository.saveAll(newBots);
    }
}
