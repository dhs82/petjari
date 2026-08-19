package org.example.petjari.model;

import java.util.Locale;
import java.util.Optional;

/** 매물 가전/가구 옵션. 코드는 ai-service 인식 결과 및 DB {@code property_options.option_type} ENUM 과 1:1로 맞춘다. */
public enum PropertyOption {
  REFRIGERATOR("냉장고"),
  MICROWAVE("전자레인지"),
  TV("TV"),
  BED("침대"),
  WASHER("세탁기"),
  AIR_CONDITIONER("에어컨");

  private final String labelKo;

  PropertyOption(String labelKo) {
    this.labelKo = labelKo;
  }

  public String labelKo() {
    return labelKo;
  }

  /** 코드 문자열을 옵션으로 변환. 알 수 없는 값이면 {@code empty}. */
  public static Optional<PropertyOption> from(String code) {
    if (code == null) {
      return Optional.empty();
    }
    String normalized = code.trim().toUpperCase(Locale.ROOT);
    for (PropertyOption option : values()) {
      if (option.name().equals(normalized)) {
        return Optional.of(option);
      }
    }
    return Optional.empty();
  }
}
