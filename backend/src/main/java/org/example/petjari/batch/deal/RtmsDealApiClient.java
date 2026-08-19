package org.example.petjari.batch.deal;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * 국토부 실거래가(RTMS) 호출. {@code LAWD_CD}(시군구5) × {@code DEAL_YMD}(YYYYMM)로 조회, XML(DOM) 파싱.
 *
 * <p>⚠ data.go.kr WAF가 비-브라우저 User-Agent 요청을 400 Request Blocked로 막는다 → 브라우저 UA 헤더 필수.
 */
@Component
public class RtmsDealApiClient {

  private static final Logger log = LoggerFactory.getLogger(RtmsDealApiClient.class);

  private final RtmsDealProperties props;
  private final RestClient restClient;

  public RtmsDealApiClient(RtmsDealProperties props) {
    this.props = props;
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(props.connectTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(props.readTimeoutMs()));
    this.restClient =
        RestClient.builder()
            .requestFactory(factory)
            .defaultHeader("User-Agent", props.userAgent())
            .build();
  }

  /** 한 페이지 응답(아이템 + 전체 건수). */
  public record DealApiPage(List<RawDeal> items, int totalCount) {}

  public DealApiPage fetchPage(
      String dealType, String lawdCd, String dealYmd, int pageNo, int numOfRows) {
    URI uri = buildUri(dealType, lawdCd, dealYmd, pageNo, numOfRows);
    String body = restClient.get().uri(uri).retrieve().body(String.class);
    Document doc = parse(body);

    int totalCount = intText(doc.getDocumentElement(), "totalCount");
    List<RawDeal> items = new ArrayList<>();
    NodeList nodes = doc.getElementsByTagName("item");
    for (int i = 0; i < nodes.getLength(); i++) {
      Node node = nodes.item(i);
      if (node instanceof Element element) {
        items.add(toRaw(dealType, element));
      }
    }
    log.info(
        "RTMS deal page fetched: dealType={}, lawdCd={}, dealYmd={}, pageNo={}, items={},"
            + " totalCount={}",
        dealType,
        lawdCd,
        dealYmd,
        pageNo,
        items.size(),
        totalCount);
    return new DealApiPage(items, totalCount);
  }

  private URI buildUri(String dealType, String lawdCd, String dealYmd, int pageNo, int numOfRows) {
    RtmsDealProperties.Endpoint endpoint = props.endpoint(dealType);
    if (endpoint == null) {
      throw new IllegalArgumentException("알 수 없는 실거래가 dealType: " + dealType);
    }
    return UriComponentsBuilder.fromUriString(endpoint.baseUrl())
        .pathSegment(endpoint.operation())
        .queryParam("serviceKey", props.serviceKey())
        .queryParam("LAWD_CD", lawdCd)
        .queryParam("DEAL_YMD", dealYmd)
        .queryParam("pageNo", pageNo)
        .queryParam("numOfRows", numOfRows)
        .build()
        .encode()
        .toUri();
  }

  private Document parse(String body) {
    try {
      DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
      dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      dbf.setExpandEntityReferences(false);
      Document doc =
          dbf.newDocumentBuilder()
              .parse(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
      String resultCode = firstText(doc.getDocumentElement(), "resultCode");
      if (resultCode != null
          && !resultCode.isBlank()
          && !"00".equals(resultCode)
          && !"000".equals(resultCode)) {
        String msg = firstText(doc.getDocumentElement(), "resultMsg");
        throw new IllegalStateException(
            "RTMS API error: resultCode=" + resultCode + ", resultMsg=" + msg);
      }
      return doc;
    } catch (IllegalStateException e) {
      throw e;
    } catch (Exception e) {
      String preview = body == null ? "null" : body.substring(0, Math.min(body.length(), 300));
      throw new IllegalStateException("RTMS parse failed. body=" + preview, e);
    }
  }

  private RawDeal toRaw(String dealType, Element item) {
    // 건물명 태그가 유형마다 다르다: 아파트 aptNm / 연립다세대 mhouseNm / 오피스텔 offiNm /
    // 단독·다가구는 건물명이 없어 주택유형(houseType: 단독·다가구)을 이름으로 쓴다.
    String name = firstNonNull(text(item, "aptNm"), text(item, "mhouseNm"), text(item, "offiNm"));
    if (name == null) {
      name = text(item, "houseType");
    }
    // 면적: 아파트·연립·오피스텔은 전용면적(excluUseAr), 단독·다가구는 연면적(totalFloorAr)
    String area = text(item, "excluUseAr");
    if (area == null) {
      area = text(item, "totalFloorAr");
    }
    return RawDeal.builder()
        .dealType(dealType)
        .aptName(name)
        .sggCd(text(item, "sggCd"))
        .umdCd(text(item, "umdCd"))
        .umdName(text(item, "umdNm"))
        .jibun(text(item, "jibun"))
        .exclusiveArea(area)
        .floor(text(item, "floor"))
        .buildYear(text(item, "buildYear"))
        .dealAmount(text(item, "dealAmount")) // 매매
        .deposit(text(item, "deposit")) // 전월세 보증금
        .monthlyRent(text(item, "monthlyRent")) // 전월세 월세
        .dealYear(text(item, "dealYear"))
        .dealMonth(text(item, "dealMonth"))
        .dealDay(text(item, "dealDay"))
        .build();
  }

  private static String text(Element parent, String tag) {
    NodeList nodes = parent.getElementsByTagName(tag);
    if (nodes.getLength() == 0) {
      return null;
    }
    String t = nodes.item(0).getTextContent();
    if (t == null) {
      return null;
    }
    String trimmed = t.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static String firstNonNull(String... values) {
    for (String v : values) {
      if (v != null) {
        return v;
      }
    }
    return null;
  }

  private static String firstText(Element root, String tag) {
    NodeList nodes = root.getElementsByTagName(tag);
    return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent();
  }

  private static int intText(Element root, String tag) {
    String t = firstText(root, tag);
    if (t == null || t.isBlank()) {
      return 0;
    }
    try {
      return Integer.parseInt(t.trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
