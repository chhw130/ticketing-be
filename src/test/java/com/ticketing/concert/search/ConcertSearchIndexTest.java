package com.ticketing.concert.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.ticketing.concert.domain.ConcertStatus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Spring 없이 로컬 Elasticsearch(docker compose)에 테스트용 인덱스를 만들어 검색 규칙을 확인한다.
 * 메모리를 많이 써서 테스트용 컨테이너를 따로 띄우지 않는다. 켜져 있지 않으면 건너뛴다.
 */
class ConcertSearchIndexTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private static final String INDEX = "test-concerts";

    private static ElasticsearchClient client;
    private static ConcertSearchIndex index;

    @BeforeAll
    static void setUp() throws IOException {
        client = ElasticsearchClient.of(b -> b.host("http://localhost:9200"));
        assumeTrue(isRunning(), "docker compose up -d elasticsearch 로 먼저 켜야 한다");
        index = new ConcertSearchIndex(client, INDEX);
        index.replaceAll(Map.of(
                1L, concert("호두까기인형 [평택]", "평택시남부문예회관", "경기도", "2027-01-30"),
                2L, concert("호두까기 인형", "예술의전당", "서울특별시", "2026-12-11"),
                3L, concert("목각 인형 콘서트", "블루스퀘어", "서울특별시", "2026-12-01"),
                4L, concert("Tiffany Day HALO WORLD TOUR", "무신사 개러지", "서울특별시", "2027-02-03")));
    }

    @AfterAll
    static void tearDown() throws IOException {
        if (isRunning()) {
            List<String> indices = List.copyOf(client.indices().get(g -> g.index(INDEX + "-*")).indices().keySet());
            client.indices().delete(d -> d.index(indices));
        }
        client.close();
    }

    @Test
    void 띄어쓰기가_달라도_찾는다() throws IOException {
        assertThat(search("호두까기 인형")).containsExactlyInAnyOrder(1L, 2L);
        assertThat(search("호두까기인형")).containsExactlyInAnyOrder(1L, 2L);
        assertThat(search("예술의 전당")).containsExactly(2L);
    }

    @Test
    void 공연명과_지역을_섞어도_찾는다() throws IOException {
        assertThat(search("호두까기 서울")).containsExactly(2L);
    }

    @Test
    void 단어의_일부나_소문자로도_찾는다() throws IOException {
        assertThat(search("두까")).containsExactlyInAnyOrder(1L, 2L);
        assertThat(search("halo")).containsExactly(4L);
    }

    @Test
    void 공연상태로_거른다() throws IOException {
        assertThat(index.search(ConcertStatus.UPCOMING, "인형", TODAY, 1, 8).concertIds()).containsExactly(1L);
        assertThat(index.search(ConcertStatus.ONGOING, "인형", TODAY, 1, 8).concertIds()).containsExactly(2L);
        assertThat(index.search(ConcertStatus.ENDED, "인형", TODAY, 1, 8).concertIds()).containsExactly(3L);
    }

    @Test
    void 한_페이지만_주고_전체_건수를_함께_준다() throws IOException {
        ConcertSearchResult result = index.search(null, "인형", TODAY, 2, 2);

        assertThat(result.concertIds()).hasSize(1);
        assertThat(result.total()).isEqualTo(3);
    }

    @Test
    void 추가하고_지운_공연이_반영되고_다시_채워도_인덱스는_하나다() throws IOException {
        index.save(9L, concert("임시 발레", "세종문화회관", "서울특별시", "2027-01-01"));
        client.indices().refresh();
        assertThat(search("임시 발레")).containsExactly(9L);

        index.delete(9L);
        client.indices().refresh();
        assertThat(search("임시 발레")).isEmpty();
        assertThat(client.indices().get(g -> g.index(INDEX + "-*")).indices()).hasSize(1);
    }

    private static boolean isRunning() {
        try {
            return client.ping().value();
        } catch (IOException e) {
            return false;
        }
    }

    private List<Long> search(String keyword) throws IOException {
        return index.search(null, keyword, TODAY, 1, 8).concertIds();
    }

    private static ConcertDocument concert(String title, String venue, String area, String date) {
        return new ConcertDocument(title, venue, area, date, date);
    }
}
