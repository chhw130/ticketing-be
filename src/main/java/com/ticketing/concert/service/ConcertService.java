package com.ticketing.concert.service;

import com.ticketing.concert.domain.Concert;
import com.ticketing.concert.domain.ConcertStatus;
import com.ticketing.concert.dto.ConcertResponse;
import com.ticketing.concert.repository.ConcertQueryRepository;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.search.ConcertSearchResult;
import com.ticketing.concert.search.ConcertSearchService;
import com.ticketing.global.common.PageResponse;
import com.ticketing.global.error.BusinessException;
import com.ticketing.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConcertService {

    private final ConcertRepository concertRepository;
    private final ConcertQueryRepository concertQueryRepository;
    private final ConcertSearchService concertSearchService;

    /**
     * @param page 1부터 시작하는 페이지 번호
     */
    public PageResponse<ConcertResponse> search(ConcertStatus status, String keyword, int page, int size) {
        LocalDate today = LocalDate.now();
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Concert> concerts = (StringUtils.hasText(keyword)
                ? concertSearchService.search(status, keyword, today, page, size)
                : Optional.<ConcertSearchResult>empty())
                .map(result -> toPage(result, pageable))
                .orElseGet(() -> concertQueryRepository.search(status, keyword, today, pageable));
        return PageResponse.of(concerts, ConcertResponse::from);
    }

    private Page<Concert> toPage(ConcertSearchResult result, Pageable pageable) {
        Map<Long, Concert> concerts = concertRepository.findAllById(result.concertIds()).stream()
                .collect(Collectors.toMap(Concert::getId, Function.identity()));
        // IN 조회는 순서를 지켜 주지 않으므로 검색 순위대로 다시 놓는다
        List<Concert> ranked = result.concertIds().stream().map(concerts::get).filter(Objects::nonNull).toList();
        return new PageImpl<>(ranked, pageable, result.total());
    }

    public ConcertResponse findById(Long id) {
        Concert concert = concertRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.CONCERT_NOT_FOUND, "id=" + id));
        return ConcertResponse.from(concert);
    }


}
