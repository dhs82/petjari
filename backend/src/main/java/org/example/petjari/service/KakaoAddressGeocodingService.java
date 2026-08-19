package org.example.petjari.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Service
public class KakaoAddressGeocodingService implements AddressGeocodingService {

  private final RestClient restClient;
  private final String restApiKey;

  public KakaoAddressGeocodingService(
      RestClient.Builder restClientBuilder,
      @Value("${petjari.external.kakao-local.base-url:https://dapi.kakao.com}") String baseUrl,
      @Value("${KAKAO_REST_API_KEY:}") String restApiKey) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.restApiKey = restApiKey;
  }

  @Override
  public Optional<Coordinates> findCoordinates(String address) {
    if (!StringUtils.hasText(address)) {
      return Optional.empty();
    }
    if (!StringUtils.hasText(restApiKey)) {
      log.warn("KAKAO_REST_API_KEY is not configured; cannot geocode property address.");
      return Optional.empty();
    }

    try {
      JsonNode response =
          restClient
              .get()
              .uri(
                  uriBuilder ->
                      uriBuilder
                          .path("/v2/local/search/address.json")
                          .queryParam("query", address.trim())
                          .build())
              .header("Authorization", "KakaoAK " + restApiKey)
              .retrieve()
              .body(JsonNode.class);

      JsonNode firstDocument = response == null ? null : response.path("documents").path(0);
      if (firstDocument == null || firstDocument.isMissingNode()) {
        return Optional.empty();
      }

      double longitude = firstDocument.path("x").asDouble(Double.NaN);
      double latitude = firstDocument.path("y").asDouble(Double.NaN);
      if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) {
        return Optional.empty();
      }
      return Optional.of(new Coordinates(latitude, longitude));
    } catch (RestClientException e) {
      // 주소와 예외 메시지/stack에는 query URI가 포함될 수 있으므로 안전한 예외 유형만 기록한다.
      log.warn("Property address geocoding failed; type={}", e.getClass().getSimpleName());
      return Optional.empty();
    }
  }
}
