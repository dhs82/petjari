package org.example.petjari.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * ai-service {@code POST /distortion/detect} 응답. 매물 사진의 비율 왜곡(가로 늘림) 판정.
 *
 * <p>{@code distorted} 가 핵심 플래그, {@code score}/{@code reason} 은 부가 설명. ai-service 응답에는
 * signals·forensic 등 더 많은 필드가 있으나 백엔드는 판정 결과만 사용하므로 미지정 필드는 무시한다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PropertyDistortionDetection(boolean distorted, Double score, String reason) {}
