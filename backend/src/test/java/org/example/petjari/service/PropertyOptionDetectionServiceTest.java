package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.example.petjari.model.PropertyDistortionDetection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
@DisplayName("PropertyOptionDetectionService 비율 왜곡 탐지")
class PropertyOptionDetectionServiceTest {

  @Mock private YoloDetectionClient yoloDetectionClient;
  @Mock private MultipartFile file;

  @InjectMocks private PropertyOptionDetectionService service;

  @Test
  @DisplayName("AI 인식이 비활성이면 ai-service를 호출하지 않고 null(미검사)을 반환한다")
  void detectDistortion_returnsNull_whenDisabled() {
    // given
    lenient().when(file.isEmpty()).thenReturn(false);
    when(yoloDetectionClient.isEnabled()).thenReturn(false);

    // when
    Boolean result = service.detectDistortion(file);

    // then
    assertThat(result).isNull();
    verify(yoloDetectionClient, never()).detectDistortion(file);
  }

  @Test
  @DisplayName("빈 파일이면 호출하지 않고 null을 반환한다")
  void detectDistortion_returnsNull_whenFileEmpty() {
    // given
    when(file.isEmpty()).thenReturn(true);

    // when
    Boolean result = service.detectDistortion(file);

    // then
    assertThat(result).isNull();
    verify(yoloDetectionClient, never()).detectDistortion(file);
  }

  @Test
  @DisplayName("파일이 null이면 null을 반환한다")
  void detectDistortion_returnsNull_whenFileNull() {
    assertThat(service.detectDistortion(null)).isNull();
  }

  @Test
  @DisplayName("활성 상태이면 ai-service 판정 결과(distorted)를 그대로 반환한다")
  void detectDistortion_returnsFlag_whenEnabled() {
    // given
    when(file.isEmpty()).thenReturn(false);
    when(yoloDetectionClient.isEnabled()).thenReturn(true);
    when(yoloDetectionClient.detectDistortion(file))
        .thenReturn(new PropertyDistortionDetection(true, 0.99, "가로 방향 디테일 손실 감지"));

    // when
    Boolean result = service.detectDistortion(file);

    // then
    assertThat(result).isTrue();
  }

  @Test
  @DisplayName("ai-service 통신 실패(null)면 업로드를 막지 않도록 null로 폴백한다")
  void detectDistortion_returnsNull_whenClientFails() {
    // given
    when(file.isEmpty()).thenReturn(false);
    when(yoloDetectionClient.isEnabled()).thenReturn(true);
    when(yoloDetectionClient.detectDistortion(file)).thenReturn(null);

    // when
    Boolean result = service.detectDistortion(file);

    // then
    assertThat(result).isNull();
  }
}
