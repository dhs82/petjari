package org.example.petjari.batch.building;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 건축물대장 표제부(getBrTitleInfo) 호출. 필지(시군구·법정동·번지)로 조회해 대표 건물 1건을 반환한다.
 *
 * <p>한 필지에 여러 동(표제부 row)이 올 수 있어 승용승강기수(rideUseElvtCnt)가 가장 큰 동을 대표로 택한다(엘리베이터 유무 판단 목적).
 */
@Component
public class BuildingRegisterApiClient {

  private static final Logger log = LoggerFactory.getLogger(BuildingRegisterApiClient.class);

  private final BuildingRegisterProperties props;
  private final ObjectMapper objectMapper;
  private final RestClient restClient;

  public BuildingRegisterApiClient(BuildingRegisterProperties props, ObjectMapper objectMapper) {
    this.props = props;
    this.objectMapper = objectMapper;
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(props.connectTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(props.readTimeoutMs()));
    this.restClient = RestClient.builder().requestFactory(factory).build();
  }

  public Optional<BuildingInfo> fetchBuilding(
      String sigunguCd, String bjdongCd, String platGbCd, String bun, String ji) {
    URI uri = buildUri(sigunguCd, bjdongCd, platGbCd, bun, ji);
    String body = restClient.get().uri(uri).retrieve().body(String.class);
    JsonNode root = parse(body);
    JsonNode item = root.path("response").path("body").path("items").path("item");

    JsonNode representative = null;
    int bestElevator = -1;
    for (JsonNode node : itemNodes(item)) {
      int elevator = intOf(node, "rideUseElvtCnt");
      if (representative == null || elevator > bestElevator) {
        representative = node;
        bestElevator = elevator;
      }
    }
    if (representative == null) {
      return Optional.empty();
    }
    return Optional.of(toBuildingInfo(representative));
  }

  private URI buildUri(String sigunguCd, String bjdongCd, String platGbCd, String bun, String ji) {
    return UriComponentsBuilder.fromUriString(props.baseUrl())
        .pathSegment(props.operation())
        .queryParam("serviceKey", props.serviceKey())
        .queryParam("sigunguCd", sigunguCd)
        .queryParam("bjdongCd", bjdongCd)
        .queryParam("platGbCd", platGbCd == null ? "0" : platGbCd)
        .queryParam("bun", bun)
        .queryParam("ji", ji)
        .queryParam("numOfRows", 30)
        .queryParam("pageNo", 1)
        .queryParam("_type", "json")
        .build()
        .encode()
        .toUri();
  }

  private JsonNode parse(String body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      String resultCode = root.path("response").path("header").path("resultCode").asText("");
      if (!resultCode.isEmpty() && !"00".equals(resultCode) && !"0".equals(resultCode)) {
        String resultMsg = root.path("response").path("header").path("resultMsg").asText("");
        throw new IllegalStateException(
            "Building register API error: resultCode=" + resultCode + ", resultMsg=" + resultMsg);
      }
      return root;
    } catch (IllegalStateException e) {
      throw e;
    } catch (Exception e) {
      String preview = body == null ? "null" : body.substring(0, Math.min(body.length(), 300));
      throw new IllegalStateException("Building register parse failed. body=" + preview, e);
    }
  }

  private java.util.List<JsonNode> itemNodes(JsonNode item) {
    java.util.List<JsonNode> nodes = new java.util.ArrayList<>();
    if (item.isArray()) {
      item.forEach(nodes::add);
    } else if (item.isObject()) {
      nodes.add(item);
    }
    return nodes;
  }

  private BuildingInfo toBuildingInfo(JsonNode n) {
    return new BuildingInfo(
        text(n, "mgmBldrgstPk"),
        text(n, "sigunguCd"),
        text(n, "bjdongCd"),
        text(n, "bun"),
        text(n, "ji"),
        text(n, "platPlc"),
        text(n, "newPlatPlc"),
        text(n, "bldNm"),
        text(n, "mainPurpsCdNm"),
        decimal(n, "totArea"),
        integer(n, "grndFlrCnt"),
        integer(n, "ugrndFlrCnt"),
        integer(n, "rideUseElvtCnt"),
        text(n, "useAprDay"));
  }

  private static String text(JsonNode n, String field) {
    JsonNode v = n.get(field);
    if (v == null || v.isNull()) {
      return null;
    }
    String s = v.asText().trim();
    return s.isEmpty() ? null : s;
  }

  private static Integer integer(JsonNode n, String field) {
    String s = text(n, field);
    if (s == null) {
      return null;
    }
    try {
      return Integer.valueOf(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static int intOf(JsonNode n, String field) {
    Integer v = integer(n, field);
    return v == null ? 0 : v;
  }

  private static BigDecimal decimal(JsonNode n, String field) {
    String s = text(n, field);
    if (s == null) {
      return null;
    }
    try {
      return new BigDecimal(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
