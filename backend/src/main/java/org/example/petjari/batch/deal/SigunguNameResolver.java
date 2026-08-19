package org.example.petjari.batch.deal;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.example.petjari.util.JsonSupport;
import org.springframework.stereotype.Component;

/**
 * 시군구코드(5자리) → 시군구명/시도명 매핑. {@code resources/data/sigungu.json}(code/name/sido)과 {@code
 * data/sido.json}(code/name)을 1회 로드한다. 실거래가 좌표 지오코딩 시 "{시도명} {시군구명} {법정동명} {지번}" 주소를 만들기 위한 보조.
 * 시도명을 붙여야 동명 시군구(예: 여러 시의 "중구")가 섞이지 않고 정확히 지오코딩된다.
 */
@Component
public class SigunguNameResolver {

  private final Map<String, String> nameByCode = new HashMap<>();
  private final Map<String, String> sidoByCode = new HashMap<>();
  private final Map<String, String> sidoNameByCode = new HashMap<>();

  public SigunguNameResolver() throws IOException {
    loadSigungu();
    loadSido();
  }

  private void loadSigungu() throws IOException {
    try (InputStream in =
        Thread.currentThread().getContextClassLoader().getResourceAsStream("data/sigungu.json")) {
      if (in == null) {
        return;
      }
      JsonNode root = JsonSupport.mapper().readTree(in);
      for (JsonNode node : root) {
        String code = node.path("code").asText(null);
        String name = node.path("name").asText(null);
        String sido = node.path("sido").asText(null);
        if (code != null && name != null) {
          nameByCode.put(code, name);
          if (sido != null) {
            sidoByCode.put(code, sido);
          }
        }
      }
    }
  }

  private void loadSido() throws IOException {
    try (InputStream in =
        Thread.currentThread().getContextClassLoader().getResourceAsStream("data/sido.json")) {
      if (in == null) {
        return;
      }
      JsonNode root = JsonSupport.mapper().readTree(in);
      for (JsonNode node : root) {
        String code = node.path("code").asText(null);
        String name = node.path("name").asText(null);
        if (code != null && name != null) {
          sidoNameByCode.put(code, name);
        }
      }
    }
  }

  /** 시군구명(없으면 null). */
  public String nameOf(String sigunguCd) {
    return sigunguCd == null ? null : nameByCode.get(sigunguCd);
  }

  /** "{시도명} {시군구명}" 전체 명칭(시군구명만 알면 그것만, 둘 다 없으면 null). 지번 지오코딩 주소 조립용. */
  public String fullNameOf(String sigunguCd) {
    String sigungu = nameOf(sigunguCd);
    if (sigungu == null) {
      return null;
    }
    String sidoCode = sidoByCode.get(sigunguCd);
    if (sidoCode == null && sigunguCd != null && sigunguCd.length() >= 2) {
      sidoCode = sigunguCd.substring(0, 2);
    }
    String sido = sidoCode == null ? null : sidoNameByCode.get(sidoCode);
    return sido == null ? sigungu : sido + " " + sigungu;
  }
}
