package org.example.petjari.model;

import java.util.List;

/**
 * ai-service(YOLO) 옵션 인식 결과. 와이어 포맷은 ai-service 의 {@code POST /detect} 응답과 동일하다.
 *
 * <p>{@code options} 는 인식된 옵션 코드 목록(신뢰도 내림차순), {@code detections} 는 코드별 한국어 라벨·신뢰도.
 */
public final class PropertyOptionDetection {

  private PropertyOptionDetection() {}

  public record Item(String option, String labelKo, Double confidence) {}

  public record Response(List<String> options, List<Item> detections) {}
}
