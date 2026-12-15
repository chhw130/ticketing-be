package com.ticketing.kopis;

import com.ticketing.TestcontainersConfig;
import com.ticketing.concert.domain.ConcertStatus;
import com.ticketing.concert.domain.Genre;
import com.ticketing.concert.dto.ConcertResponse;
import com.ticketing.concert.repository.ConcertKopisRepository;
import com.ticketing.concert.repository.ConcertRepository;
import com.ticketing.concert.service.ConcertService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class KopisSyncServiceTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    KopisProperties properties;
    @Autowired
    ConcertKopisRepository concertKopisRepository;
    @Autowired
    TransactionTemplate transactionTemplate;
    @Autowired
    EntityManager entityManager;
    @Autowired
    ConcertService concertService;
    @Autowired
    ConcertRepository concertRepository;

    @Test
    void 다시_가져오면_새로_만들지_않고_내용만_바꾼다() {
        // @MockitoBean을 쓰면 이 테스트만을 위한 컨테이너가 한 벌 더 뜬다
        KopisClient kopisClient = mock(KopisClient.class);
        KopisSyncService kopisSyncService = new KopisSyncService(
                properties, kopisClient, concertRepository, concertKopisRepository, transactionTemplate, event -> { });
        when(kopisClient.fetchAll(any(), any()))
                .thenReturn(List.of(concert("동기화테스트 이전")))
                .thenReturn(List.of(concert("동기화테스트 이후")));

        kopisSyncService.sync(TODAY);
        Long id = search().getFirst().id();
        kopisSyncService.sync(TODAY);
        entityManager.clear(); // JDBC로 바꾼 내용은 이미 읽은 엔티티에 반영되지 않는다

        assertThat(search()).singleElement().satisfies(found -> {
            assertThat(found.id()).isEqualTo(id);
            assertThat(found.title()).isEqualTo("동기화테스트 이후");
            assertThat(found.genre()).isEqualTo(Genre.KOREAN_MUSIC);
            assertThat(found.status()).isEqualTo(ConcertStatus.ONGOING);
        });
        assertThat(concertRepository.findLastSyncedAt()).hasValueSatisfying(
                syncedAt -> assertThat(syncedAt.toLocalDate()).isEqualTo(TODAY));
    }

    @Test
    void 테스트에서는_인증키가_비어_있어_외부를_호출하지_않는다() {
        assertThat(properties.serviceKey()).isEmpty();
    }

    private List<ConcertResponse> search() {
        return concertService.search(null, "동기화테스트", 1, 8).content();
    }

    private KopisConcert concert(String title) {
        return new KopisConcert("PF-TEST", title, "국립국악원", Genre.KOREAN_MUSIC,
                TODAY.minusDays(1), TODAY.plusDays(1), "서울특별시", "https://kopis.or.kr/upload/a.gif");
    }
}
