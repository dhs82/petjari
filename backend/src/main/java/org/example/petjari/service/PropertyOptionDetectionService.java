package org.example.petjari.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.PropertyDistortionDetection;
import org.example.petjari.model.PropertyOptionDetection;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** 매물 사진에서 가전/가구 옵션을 인식한다(ai-service 호출). 등록 폼 자동 체크용. */
@Service
@RequiredArgsConstructor
public class PropertyOptionDetectionService {

  private static final int MAX_FILES = 10;

  private final YoloDetectionClient yoloDetectionClient;

  /** 업로드한 사진들을 분석해 인식된 옵션을 반환. 트랜잭션 밖(외부 HTTP)이므로 @Transactional 없음. */
  public PropertyOptionDetection.Response detect(List<MultipartFile> files) {
    if (!yoloDetectionClient.isEnabled()) {
      throw new IllegalStateException("AI 옵션 인식 기능이 비활성화되어 있습니다.");
    }
    if (files == null || files.isEmpty()) {
      throw new IllegalArgumentException("분석할 사진을 선택해주세요.");
    }
    List<MultipartFile> nonEmpty =
        files.stream().filter(file -> file != null && !file.isEmpty()).limit(MAX_FILES).toList();
    if (nonEmpty.isEmpty()) {
      throw new IllegalArgumentException("분석할 사진을 선택해주세요.");
    }
    return yoloDetectionClient.detect(nonEmpty);
  }

  /**
   * 사진 1장의 비율 왜곡(가로 늘림) 여부를 판정. AI 비활성·빈 파일·통신 실패 시 {@code null}(미검사).
   *
   * <p>업로드 부가 기능이라 예외를 던지지 않고 null 로 폴백한다 — 업로드 자체는 영향받지 않는다.
   */
  public Boolean detectDistortion(MultipartFile file) {
    if (file == null || file.isEmpty() || !yoloDetectionClient.isEnabled()) {
      return null;
    }
    PropertyDistortionDetection result = yoloDetectionClient.detectDistortion(file);
    return result == null ? null : result.distorted();
  }
}
