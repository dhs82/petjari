package org.example.petjari.batch.support;

import java.util.LinkedHashMap;
import java.util.Map;
import org.example.petjari.util.JsonSupport;

/**
 * 통합 {@code facilities.attributes}(JSON) 빌더. 시설 타입별 부가 컬럼(진료종별/학교급/브랜드/세부유형 등)을 하나의 JSON 문자열로 묶는다.
 *
 * <p>JSON_OBJECT 같은 DB 함수 대신 Java에서 문자열을 만들어 평범한 파라미터로 넘긴다 → MySQL(JSON 컬럼)·H2(테스트) 모두 호환.
 */
public final class FacilityAttributes {

  private FacilityAttributes() {}

  /** key, value, key, value … 가변인자를 JSON 객체 문자열로. null 값은 제외한다. */
  public static String toJson(Object... keyValues) {
    if (keyValues.length % 2 != 0) {
      throw new IllegalArgumentException("key/value 쌍이 맞지 않습니다: " + keyValues.length);
    }
    Map<String, Object> map = new LinkedHashMap<>();
    for (int i = 0; i < keyValues.length; i += 2) {
      Object value = keyValues[i + 1];
      if (value != null) {
        map.put(String.valueOf(keyValues[i]), value);
      }
    }
    try {
      return JsonSupport.mapper().writeValueAsString(map);
    } catch (Exception e) {
      return "{}";
    }
  }
}
