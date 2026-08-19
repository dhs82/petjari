package org.example.petjari.batch.hospital;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 건강보험심사평가원 병원정보서비스(getHospBasisList) 실제 호출 구현.
 *
 * <p>data.go.kr 표준 JSON 응답({@code _type=json})을 파싱한다. 디코딩 인증키를 쿼리 파라미터로 넘기고 URI 빌더가 1회 인코딩한다.
 */
@Component
public class HiraHospitalApiClient implements HospitalApiClient {

  private static final Logger log = LoggerFactory.getLogger(HiraHospitalApiClient.class);

  private final HiraHospitalProperties props;
  private final ObjectMapper objectMapper;
  private final RestClient restClient;

  public HiraHospitalApiClient(HiraHospitalProperties props, ObjectMapper objectMapper) {
    this.props = props;
    this.objectMapper = objectMapper;
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(props.connectTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(props.readTimeoutMs()));
    this.restClient = RestClient.builder().requestFactory(factory).build();
  }

  @Override
  public HospitalApiPage fetchPage(int pageNo, int numOfRows, String sidoCd) {
    URI uri = buildUri(pageNo, numOfRows, sidoCd);
    String requestParams = requestParamsJson(pageNo, numOfRows, sidoCd);

    String body = restClient.get().uri(uri).retrieve().body(String.class);
    JsonNode root = parse(body);
    JsonNode responseBody = root.path("response").path("body");

    int totalCount = responseBody.path("totalCount").asInt(0);
    List<RawHospital> items = new ArrayList<>();
    for (JsonNode item : itemNodes(responseBody)) {
      items.add(toRawHospital(item, requestParams));
    }
    log.info(
        "HIRA hospital page fetched: pageNo={}, numOfRows={}, items={}, totalCount={}",
        pageNo,
        numOfRows,
        items.size(),
        totalCount);
    return new HospitalApiPage(items, totalCount);
  }

  private URI buildUri(int pageNo, int numOfRows, String sidoCd) {
    UriComponentsBuilder builder =
        UriComponentsBuilder.fromUriString(props.baseUrl())
            .pathSegment(props.operation())
            .queryParam("serviceKey", props.serviceKey())
            .queryParam("pageNo", pageNo)
            .queryParam("numOfRows", numOfRows)
            .queryParam("_type", "json");
    if (sidoCd != null && !sidoCd.isBlank()) {
      builder.queryParam("sidoCd", sidoCd);
    }
    // 디코딩 키를 1회만 인코딩한다(이미 인코딩된 키를 쓰면 이중 인코딩되므로 디코딩 키 사용이 전제).
    return builder.build().encode().toUri();
  }

  private JsonNode parse(String body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      String resultCode = root.path("response").path("header").path("resultCode").asText("");
      if (!resultCode.isEmpty() && !"00".equals(resultCode)) {
        String resultMsg = root.path("response").path("header").path("resultMsg").asText("");
        throw new IllegalStateException(
            "HIRA API error: resultCode=" + resultCode + ", resultMsg=" + resultMsg);
      }
      return root;
    } catch (IllegalStateException e) {
      throw e;
    } catch (Exception e) {
      // XML 오류 페이지 등 JSON이 아닌 응답이면 본문 앞부분을 함께 남겨 디버깅을 돕는다.
      String preview = body == null ? "null" : body.substring(0, Math.min(body.length(), 300));
      throw new IllegalStateException("HIRA API response parse failed. body=" + preview, e);
    }
  }

  /** items.item이 배열/단일객체/빈문자열 어느 형태로 와도 안전하게 순회한다. */
  private List<JsonNode> itemNodes(JsonNode responseBody) {
    JsonNode item = responseBody.path("items").path("item");
    List<JsonNode> nodes = new ArrayList<>();
    if (item.isArray()) {
      item.forEach(nodes::add);
    } else if (item.isObject()) {
      nodes.add(item);
    }
    return nodes;
  }

  private RawHospital toRawHospital(JsonNode item, String requestParams) {
    return RawHospital.builder()
        .ykiho(text(item, "ykiho"))
        .rawPayload(item.toString())
        .requestParams(requestParams)
        .yadmNm(text(item, "yadmNm"))
        .clCd(text(item, "clCd"))
        .clCdNm(text(item, "clCdNm"))
        .sidoCd(text(item, "sidoCd"))
        .sggCd(text(item, "sgguCd"))
        .emdongNm(text(item, "emdongNm"))
        .postNo(text(item, "postNo"))
        .addr(text(item, "addr"))
        .telno(text(item, "telno"))
        .hospUrl(text(item, "hospUrl"))
        .estbDd(text(item, "estbDd"))
        .drTotCnt(integer(item, "drTotCnt"))
        .xPos(decimal(item, "XPos"))
        .yPos(decimal(item, "YPos"))
        .build();
  }

  private String requestParamsJson(int pageNo, int numOfRows, String sidoCd) {
    ObjectNode node = objectMapper.createObjectNode();
    node.put("operation", props.operation());
    node.put("pageNo", pageNo);
    node.put("numOfRows", numOfRows);
    node.put("sidoCd", sidoCd);
    return node.toString();
  }

  private static String text(JsonNode item, String field) {
    JsonNode value = item.get(field);
    if (value == null || value.isNull()) {
      return null;
    }
    String text = value.asText().trim();
    return text.isEmpty() ? null : text;
  }

  private static Integer integer(JsonNode item, String field) {
    String text = text(item, field);
    if (text == null) {
      return null;
    }
    try {
      return Integer.valueOf(text);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static BigDecimal decimal(JsonNode item, String field) {
    String text = text(item, field);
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
