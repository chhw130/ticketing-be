package com.ticketing.kopis;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Component
public class KopisClient {

    private static final int MAX_ROWS = 100; // KOPIS가 한 번에 주는 최대 건수
    private static final int MAX_PAGES = 200;

    private final RestClient restClient;
    private final KopisProperties properties;
    private final KopisXmlParser parser;

    public KopisClient(KopisProperties properties, KopisXmlParser parser) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(20));
        this.restClient = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(requestFactory).build();
        this.properties = properties;
        this.parser = parser;
    }

    /** 주어진 기간에 하루라도 공연하는 공연을 모두 가져온다. */
    public List<KopisConcert> fetchAll(LocalDate from, LocalDate to) {
        List<KopisConcert> concerts = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            List<KopisConcert> fetched = parser.parse(fetchPage(from, to, page));
            concerts.addAll(fetched);
            if (fetched.size() < MAX_ROWS) return concerts;
        }
        throw new KopisException("KOPIS 공연이 예상보다 많습니다: " + from + " ~ " + to);
    }

    private byte[] fetchPage(LocalDate from, LocalDate to, int page) {
        try {
            return restClient.get()
                    .uri(uri -> uri.path("/pblprfr")
                            .queryParam("service", properties.serviceKey())
                            .queryParam("stdate", from.format(DateTimeFormatter.BASIC_ISO_DATE))
                            .queryParam("eddate", to.format(DateTimeFormatter.BASIC_ISO_DATE))
                            .queryParam("cpage", page)
                            .queryParam("rows", MAX_ROWS)
                            .build())
                    .retrieve()
                    .body(byte[].class);
        } catch (RestClientException e) {
            // 원본 예외에는 인증키가 든 주소가 있을 수 있어 종류만 남긴다
            throw new KopisException("KOPIS 요청 실패: page=" + page + ", " + e.getClass().getSimpleName());
        }
    }
}
