package com.ticketing.concert.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.ticketing.concert.domain.ConcertStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 공연 검색 인덱스를 읽고 쓴다. */
@Component
public class ConcertSearchIndex {

    private static final int BULK_SIZE = 1000;

    private final ElasticsearchClient client;
    private final String alias;

    public ConcertSearchIndex(ElasticsearchClient client, @Value("${search.index}") String alias) {
        this.client = client;
        this.alias = alias;
    }

    public ConcertSearchResult search(ConcertStatus status, String keyword, LocalDate today, int page, int size)
            throws IOException {
        BoolQuery.Builder query = new BoolQuery.Builder()
                // 단어가 공연명·장소·지역에 나뉘어 있어도 모두 들어 있으면 찾는다 ("호두까기 서울")
                .should(s -> s.multiMatch(m -> m
                        .query(keyword)
                        .type(TextQueryType.CrossFields)
                        .operator(Operator.And)
                        .fields("title^3", "venue", "area")))
                // 단어로 쪼개지지 않는 일부 글자만 입력해도 공연명에서 찾는다 ("두까")
                .should(s -> s.match(m -> m.field("title.compact").query(keyword).operator(Operator.And)))
                .minimumShouldMatch("1");
        filterByStatus(query, status, today.toString());

        SearchResponse<Void> response = client.search(s -> s
                .index(alias)
                .query(query.build()._toQuery())
                .sort(o -> o.score(score -> score.order(SortOrder.Desc)))
                .sort(o -> o.field(f -> f.field("startDate").order(SortOrder.Desc)))
                .source(source -> source.fetch(false))
                .trackTotalHits(t -> t.enabled(true))
                .from((page - 1) * size)
                .size(size), Void.class);

        return new ConcertSearchResult(
                response.hits().hits().stream().map(hit -> Long.valueOf(hit.id())).toList(),
                response.hits().total().value());
    }

    // ConcertStatus.of와 같은 기준이어야 한다
    private void filterByStatus(BoolQuery.Builder query, ConcertStatus status, String today) {
        if (status == null) return;
        switch (status) {
            case UPCOMING -> query.filter(f -> f.range(r -> r.date(d -> d.field("startDate").gt(today))));
            case ONGOING -> query
                    .filter(f -> f.range(r -> r.date(d -> d.field("startDate").lte(today))))
                    .filter(f -> f.range(r -> r.date(d -> d.field("endDate").gte(today))));
            case ENDED -> query.filter(f -> f.range(r -> r.date(d -> d.field("endDate").lt(today))));
        }
    }

    /** 새 인덱스를 다 채운 뒤 별칭을 옮긴다. 그동안 검색은 이전 인덱스로 계속된다. */
    public void replaceAll(Map<Long, ConcertDocument> documents) throws IOException {
        String newIndex = alias + "-" + System.currentTimeMillis();
        try (InputStream definition = new ClassPathResource("elasticsearch/concerts.json").getInputStream()) {
            client.indices().create(c -> c.index(newIndex).withJson(definition));
        }
        List<Map.Entry<Long, ConcertDocument>> entries = new ArrayList<>(documents.entrySet());
        for (int from = 0; from < entries.size(); from += BULK_SIZE) {
            saveAll(newIndex, entries.subList(from, Math.min(from + BULK_SIZE, entries.size())));
        }
        client.indices().refresh(r -> r.index(newIndex));

        Set<String> indices = client.indices().get(g -> g.index(alias + "-*")).indices().keySet();
        client.indices().updateAliases(u -> {
            indices.stream().filter(index -> !index.equals(newIndex))
                    .forEach(index -> u.actions(a -> a.removeIndex(r -> r.index(index))));
            return u.actions(a -> a.add(add -> add.index(newIndex).alias(alias)));
        });
    }

    private void saveAll(String index, List<Map.Entry<Long, ConcertDocument>> entries) throws IOException {
        BulkRequest.Builder bulk = new BulkRequest.Builder().index(index);
        entries.forEach(entry -> bulk.operations(o -> o.index(i -> i
                .id(entry.getKey().toString()).document(entry.getValue()))));
        BulkResponse response = client.bulk(bulk.build());
        // 일부만 실패해도 요청 자체는 성공으로 온다
        if (response.errors()) throw new IOException("공연 일부를 색인하지 못했습니다: " + index);
    }

    public void save(Long concertId, ConcertDocument document) throws IOException {
        // 별칭이 아직 없을 때 concerts라는 인덱스가 자동으로 생기면 별칭을 만들 수 없게 된다
        client.index(i -> i.index(alias).requireAlias(true).id(concertId.toString()).document(document));
    }

    public void delete(Long concertId) throws IOException {
        client.delete(d -> d.index(alias).id(concertId.toString()));
    }
}
