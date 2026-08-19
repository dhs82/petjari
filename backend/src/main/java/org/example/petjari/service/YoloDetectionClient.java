package org.example.petjari.service;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.example.petjari.model.PropertyDistortionDetection;
import org.example.petjari.model.PropertyOptionDetection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

/**
 * ai-service(FastAPI YOLO) 호출 클라이언트. 매물 사진을 multipart 로 보내 인식된 옵션을 받는다.
 *
 * <p>외부 마이크로서비스이므로 트랜잭션 밖에서만 호출한다(커넥션 점유 방지, code-backend §8).
 */
@Component
public class YoloDetectionClient {

  private static final Logger log = LoggerFactory.getLogger(YoloDetectionClient.class);

  private final RestClient restClient;
  private final String detectPath;
  private final String distortionPath;
  private final boolean enabled;

  public YoloDetectionClient(
      @Value("${petjari.ai.detection.base-url:http://localhost:8001}") String baseUrl,
      @Value("${petjari.ai.detection.detect-path:/detect}") String detectPath,
      @Value("${petjari.ai.detection.distortion-path:/distortion/detect}") String distortionPath,
      @Value("${petjari.ai.detection.connect-timeout-ms:3000}") int connectTimeoutMs,
      @Value("${petjari.ai.detection.read-timeout-ms:30000}") int readTimeoutMs,
      @Value("${petjari.ai.detection.enabled:true}") boolean enabled) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
    factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
    this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    this.detectPath = detectPath;
    this.distortionPath = distortionPath;
    this.enabled = enabled;
  }

  public boolean isEnabled() {
    return enabled;
  }

  /** 사진 1~N장을 ai-service 로 보내 인식된 옵션을 반환. 통신 실패 시 {@link IllegalStateException}. */
  public PropertyOptionDetection.Response detect(List<MultipartFile> files) {
    MultipartBodyBuilder builder = new MultipartBodyBuilder();
    for (MultipartFile file : files) {
      builder
          .part("files", toResource(file))
          .contentType(resolveContentType(file.getContentType()));
    }

    try {
      PropertyOptionDetection.Response response =
          restClient
              .post()
              .uri(detectPath)
              .contentType(MediaType.MULTIPART_FORM_DATA)
              .body(builder.build())
              .retrieve()
              .body(PropertyOptionDetection.Response.class);
      if (response == null) {
        return new PropertyOptionDetection.Response(List.of(), List.of());
      }
      return response;
    } catch (RestClientException e) {
      log.warn("ai-service 옵션 인식 호출 실패: {}", e.getMessage());
      throw new IllegalStateException("AI 인식 서버와 통신하지 못했습니다. 잠시 후 다시 시도하거나 옵션을 직접 선택해주세요.", e);
    }
  }

  /**
   * 사진 1장의 비율 왜곡(가로 늘림) 여부를 ai-service 로 판정. 통신 실패 시 {@code null}(미검사).
   *
   * <p>업로드 흐름의 부가 기능이므로 실패해도 업로드 자체를 막지 않는다 — 호출 측이 null 을 미검사로 처리.
   */
  public PropertyDistortionDetection detectDistortion(MultipartFile file) {
    MultipartBodyBuilder builder = new MultipartBodyBuilder();
    builder.part("file", toResource(file)).contentType(resolveContentType(file.getContentType()));

    try {
      return restClient
          .post()
          .uri(distortionPath)
          .contentType(MediaType.MULTIPART_FORM_DATA)
          .body(builder.build())
          .retrieve()
          .body(PropertyDistortionDetection.class);
    } catch (RestClientException e) {
      log.warn("ai-service 왜곡 탐지 호출 실패: {}", e.getMessage());
      return null;
    }
  }

  private ByteArrayResource toResource(MultipartFile file) {
    final String filename =
        StringUtils.hasText(file.getOriginalFilename()) ? file.getOriginalFilename() : "image";
    try {
      byte[] bytes = file.getBytes();
      return new ByteArrayResource(bytes) {
        @Override
        public String getFilename() {
          return filename;
        }
      };
    } catch (IOException e) {
      throw new IllegalStateException("사진 파일을 읽지 못했습니다.", e);
    }
  }

  private MediaType resolveContentType(String contentType) {
    if (!StringUtils.hasText(contentType)) {
      return MediaType.IMAGE_JPEG;
    }
    try {
      return MediaType.parseMediaType(contentType);
    } catch (RuntimeException e) {
      return MediaType.IMAGE_JPEG;
    }
  }
}
