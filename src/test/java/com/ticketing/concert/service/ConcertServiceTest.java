package com.ticketing.concert.service;

import com.ticketing.TestcontainersConfig;
import com.ticketing.concert.domain.ConcertStatus;
import com.ticketing.concert.domain.Genre;
import com.ticketing.concert.dto.ConcertCreateRequest;
import com.ticketing.concert.dto.ConcertResponse;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.global.common.PageResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfig.class)
class ConcertServiceTest {

	@Autowired
	ConcertRepository concertRepository;

	@Autowired
	ConcertService concertService;

	// 절대 존재하지 않을 id. "없는 공연" 테스트에 쓴다
	private static final Long NOT_EXIST_ID = Long.MAX_VALUE;

	private final List<Long> createdIds = new ArrayList<>();

	@AfterEach // 각 테스트가 끝날 때마다 실행된다
	void cleanUp() {
		concertRepository.deleteAllById(createdIds);
	}

	@Test
	void 공연명으로_찾고_한_페이지에_정한_개수만_준다() {
		for (int i = 1; i <= 9; i++) createConcert("필터테스트 " + i + "일차");

		PageResponse<ConcertResponse> first = concertService.search(null, "필터테스트", 1, 8);
		PageResponse<ConcertResponse> second = concertService.search(null, "필터테스트", 2, 8);

		assertThat(first.content()).hasSize(8);
		assertThat(first.totalElements()).isEqualTo(9);
		assertThat(first.totalPages()).isEqualTo(2);
		assertThat(second.content()).hasSize(1).doesNotContainAnyElementsOf(first.content());
	}

	@Test
	void 공연상태와_공연명을_함께_적용한다() {
		LocalDate today = LocalDate.now();
		createConcert("상태테스트 예정", today.plusDays(1), today.plusDays(2));
		createConcert("상태테스트 오늘 시작", today, today.plusDays(2));
		createConcert("상태테스트 오늘 종료", today.minusDays(2), today);
		createConcert("상태테스트 종료", today.minusDays(2), today.minusDays(1));

		assertThat(searchTitles(ConcertStatus.UPCOMING)).containsExactly("상태테스트 예정");
		assertThat(searchTitles(ConcertStatus.ONGOING)).containsExactly("상태테스트 오늘 시작", "상태테스트 오늘 종료");
		assertThat(searchTitles(ConcertStatus.ENDED)).containsExactly("상태테스트 종료");
		assertThat(searchTitles(null)).hasSize(4);
		assertThat(concertService.search(ConcertStatus.ENDED, "상태테스트", 1, 8).content())
				.extracting(ConcertResponse::status).containsOnly(ConcertStatus.ENDED);
	}

	@Test
	void 검색어의_퍼센트는_글자로_취급한다() {
		createConcert("특수문자 100% 공연");

		assertThat(concertService.search(null, "특수문자 100%", 1, 8).totalElements()).isEqualTo(1);
		assertThat(concertService.search(null, "특수%공연", 1, 8).totalElements()).isZero();
	}

	@Test
	void findById() {
		// given
		ConcertResponse created = createConcert("상세 조회 테스트");

		// when
		ConcertResponse found = concertService.findById(created.id());

		// then: record라서 필드 값이 전부 같으면 isEqualTo가 통과한다
		assertThat(found).isEqualTo(created);
	}

	@Test
	void create() {
		// when
		ConcertResponse created = createConcert("등록 테스트");

		// then: id가 발급되고, DB에 실제로 저장돼 있다
		assertThat(created.id()).isNotNull();
		assertThat(concertRepository.existsById(created.id())).isTrue();
	}

	@Test
	void update() {
		// given
		ConcertResponse created = createConcert("수정 전 제목");

		// when
		concertService.update(created.id(), request("수정 후 제목"));

		// then: 반환값이 아니라 DB에서 다시 읽어서 확인한다 (@Transactional 누락을 잡기 위해)
		assertThat(concertService.findById(created.id()).title()).isEqualTo("수정 후 제목");
	}

	@Test
	void delete() {
		// given
		ConcertResponse created = createConcert("삭제 테스트");

		// when
		concertService.delete(created.id());

		// then: DB에서 사라졌다
		assertThat(concertRepository.existsById(created.id())).isFalse();
	}



	// 헬퍼 함수
	private ConcertResponse createConcert(String title) {
		ConcertResponse created = concertService.create(request(title));
		createdIds.add(created.id());
		return created;
	}

	private void createConcert(String title, LocalDate startDate, LocalDate endDate) {
		createdIds.add(concertService.create(
				new ConcertCreateRequest(title, "강남", Genre.CONCERT, null, startDate, endDate)).id());
	}

	private List<String> searchTitles(ConcertStatus status) {
		return concertService.search(status, "상태테스트", 1, 8).content().stream().map(ConcertResponse::title).toList();
	}

	private ConcertCreateRequest request(String title) {
		return new ConcertCreateRequest(title, "강남", Genre.CONCERT, "록 페스티벌",
				LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 13));
	}

}
