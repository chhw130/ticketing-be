package com.ticketing.kopis;

import com.ticketing.concert.domain.Genre;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * KOPIS의 XML 응답을 우리 형식으로 바꾼다.
 * jackson-dataformat-xml을 추가하면 Spring이 우리 API 응답까지 XML로 줄 수 있게 되어, JDK 파서를 쓴다.
 */
@Component
public class KopisXmlParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final int MAX_TEXT_LENGTH = 100;

    public List<KopisConcert> parse(byte[] xml) {
        Element root = readRoot(xml);
        // 인증 실패 같은 오류도 HTTP 200으로 온다
        String errorCode = text(root, "returncode");
        if (errorCode != null) {
            throw new KopisException("KOPIS 오류 " + errorCode + ": " + text(root, "errmsg"));
        }

        NodeList nodes = root.getElementsByTagName("db");
        List<KopisConcert> concerts = new ArrayList<>(nodes.getLength());
        for (int i = 0; i < nodes.getLength(); i++) {
            concerts.add(toConcert((Element) nodes.item(i)));
        }
        return concerts;
    }

    private KopisConcert toConcert(Element db) {
        return new KopisConcert(
                text(db, "mt20id"),
                limit(text(db, "prfnm")),
                limit(text(db, "fcltynm")),
                toGenre(text(db, "genrenm")),
                LocalDate.parse(text(db, "prfpdfrom"), DATE),
                LocalDate.parse(text(db, "prfpdto"), DATE),
                text(db, "area"),
                toHttps(text(db, "poster")));
    }

    private Genre toGenre(String name) {
        return switch (name) {
            case "대중음악" -> Genre.CONCERT;
            case "뮤지컬" -> Genre.MUSICAL;
            case "연극" -> Genre.THEATER;
            case "서양음악(클래식)" -> Genre.CLASSIC;
            case "한국음악(국악)" -> Genre.KOREAN_MUSIC;
            case "무용(서양/한국무용)", "대중무용" -> Genre.DANCE;
            case "서커스/마술" -> Genre.CIRCUS;
            case null, default -> Genre.MIXED;
        };
    }

    // http 이미지는 https 페이지에서 차단되고, www 주소는 다시 리다이렉트된다
    private String toHttps(String url) {
        return url == null ? null : url.replaceFirst("^http://(www\\.)?kopis\\.or\\.kr", "https://kopis.or.kr");
    }

    private String limit(String text) {
        return text != null && text.length() > MAX_TEXT_LENGTH ? text.substring(0, MAX_TEXT_LENGTH) : text;
    }

    private String text(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        if (nodes.getLength() == 0) return null;
        String text = nodes.item(0).getTextContent().strip();
        return text.isEmpty() ? null : text;
    }

    private Element readRoot(byte[] xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // 외부에서 온 XML이 서버의 파일이나 내부 주소를 읽지 못하게 한다 (XXE)
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml)).getDocumentElement();
        } catch (Exception e) {
            throw new KopisException("KOPIS 응답을 XML로 읽을 수 없습니다", e);
        }
    }
}
