package com.ticketing.kopis;

import com.ticketing.concert.domain.Genre;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KopisXmlParserTest {

    private static final String HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";

    private final KopisXmlParser parser = new KopisXmlParser();

    @Test
    void XML_공연을_우리_형식으로_바꾼다() {
        String xml = HEADER + """
                <dbs><db><mt20id>PF308805</mt20id><prfnm>손혜미 피아노 독주회 &amp; 친구들</prfnm>
                <prfpdfrom>2026.12.29</prfpdfrom><prfpdto>2026.12.30</prfpdto><fcltynm>예술의전당 [서울]</fcltynm>
                <poster>http://www.kopis.or.kr/upload/pfmPoster/PF_PF308805.gif</poster><area></area>
                <genrenm>서양음악(클래식)</genrenm><openrun>N</openrun><prfstate>공연예정</prfstate></db></dbs>
                """;

        assertThat(parse(xml)).containsExactly(new KopisConcert(
                "PF308805", "손혜미 피아노 독주회 & 친구들", "예술의전당 [서울]", Genre.CLASSIC,
                LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30), null,
                "https://kopis.or.kr/upload/pfmPoster/PF_PF308805.gif"));
    }

    @Test
    void 결과가_없으면_빈_목록이다() {
        assertThat(parse(HEADER + "<dbs/>")).isEmpty();
    }

    @Test
    void 성공_상태로_온_오류_응답도_예외로_처리한다() {
        String xml = HEADER
                + "<dbs><db><returncode>02</returncode><errmsg>SERVICE KEY IS NOT REGISTERED ERROR</errmsg></db></dbs>";

        assertThatThrownBy(() -> parse(xml)).isInstanceOf(KopisException.class).hasMessageContaining("02");
    }

    private java.util.List<KopisConcert> parse(String xml) {
        return parser.parse(xml.getBytes(StandardCharsets.UTF_8));
    }
}
