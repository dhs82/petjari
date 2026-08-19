package org.example.petjari.batch.facility;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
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
 * 장애인편의시설(getDisConvFaclList) 실제 호출 구현. data.go.kr XML 응답을 DOM으로 파싱한다.
 *
 * <p>디코딩 인증키를 쿼리 파라미터로 넘기고 URI 빌더가 1회 인코딩한다(병원 클라이언트와 동일 원칙).
 */
@Component
public class WelfareDisabledFacilityApiClient implements DisabledFacilityApiClient {

  private static final Logger log = LoggerFactory.getLogger(WelfareDisabledFacilityApiClient.class);

  private final DisabledFacilityProperties props;
  private final RestClient restClient;

  public WelfareDisabledFacilityApiClient(DisabledFacilityProperties props) {
    this.props = props;
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(props.connectTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(props.readTimeoutMs()));
    this.restClient = RestClient.builder().requestFactory(factory).build();
  }

  @Override
  public FacilityApiPage fetchPage(int pageNo, int numOfRows) {
    URI uri = buildUri(pageNo, numOfRows);
    String body = restClient.get().uri(uri).retrieve().body(String.class);
    Document doc = parse(body);

    int totalCount = intText(doc.getDocumentElement(), "totalCount");
    List<RawDisabledFacility> items = new ArrayList<>();
    NodeList servNodes = doc.getElementsByTagName("servList");
    for (int i = 0; i < servNodes.getLength(); i++) {
      Node node = servNodes.item(i);
      if (node instanceof Element element) {
        items.add(toRaw(element));
      }
    }
    log.info(
        "Disabled facility page fetched: pageNo={}, numOfRows={}, items={}, totalCount={}",
        pageNo,
        numOfRows,
        items.size(),
        totalCount);
    return new FacilityApiPage(items, totalCount);
  }

  private URI buildUri(int pageNo, int numOfRows) {
    return UriComponentsBuilder.fromUriString(props.baseUrl())
        .pathSegment(props.operation())
        .queryParam("serviceKey", props.serviceKey())
        .queryParam("pageNo", pageNo)
        .queryParam("numOfRows", numOfRows)
        .build()
        .encode()
        .toUri();
  }

  private Document parse(String body) {
    try {
      DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
      // 외부 엔티티 차단(XXE 방지)
      dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      dbf.setExpandEntityReferences(false);
      DocumentBuilder builder = dbf.newDocumentBuilder();
      Document doc = builder.parse(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
      // 성공 코드는 API마다 다르다(HIRA는 "00", 이 복지 API는 "0"). 둘 다 정상으로 본다.
      // 게이트웨이 에러는 returnReasonCode(다른 구조)로 오고 servList가 없으므로 빈 페이지로 처리된다.
      String resultCode = firstText(doc.getDocumentElement(), "resultCode");
      if (resultCode != null
          && !resultCode.isBlank()
          && !"00".equals(resultCode)
          && !"0".equals(resultCode)) {
        String msg = firstText(doc.getDocumentElement(), "resultMsg");
        throw new IllegalStateException(
            "Disabled facility API error: resultCode=" + resultCode + ", resultMsg=" + msg);
      }
      return doc;
    } catch (IllegalStateException e) {
      throw e;
    } catch (Exception e) {
      String preview = body == null ? "null" : body.substring(0, Math.min(body.length(), 300));
      throw new IllegalStateException("Disabled facility API parse failed. body=" + preview, e);
    }
  }

  private RawDisabledFacility toRaw(Element servList) {
    return RawDisabledFacility.builder()
        .wfcltId(childText(servList, "wfcltId"))
        .faclNm(childText(servList, "faclNm"))
        .faclTyCd(childText(servList, "faclTyCd"))
        .lcMnad(childText(servList, "lcMnad"))
        .salStaDivCd(childText(servList, "salStaDivCd"))
        .faclLat(decimal(childText(servList, "faclLat")))
        .faclLng(decimal(childText(servList, "faclLng")))
        .build();
  }

  private static String childText(Element parent, String tag) {
    NodeList nodes = parent.getElementsByTagName(tag);
    if (nodes.getLength() == 0) {
      return null;
    }
    String text = nodes.item(0).getTextContent();
    if (text == null) {
      return null;
    }
    String trimmed = text.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static String firstText(Element root, String tag) {
    NodeList nodes = root.getElementsByTagName(tag);
    return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent();
  }

  private static int intText(Element root, String tag) {
    String text = firstText(root, tag);
    if (text == null || text.isBlank()) {
      return 0;
    }
    try {
      return Integer.parseInt(text.trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  private static BigDecimal decimal(String text) {
    if (text == null) {
      return null;
    }
    try {
      return new BigDecimal(text);
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
