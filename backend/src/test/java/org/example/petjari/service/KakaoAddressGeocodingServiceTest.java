package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.client.RestClient;

@ExtendWith(OutputCaptureExtension.class)
class KakaoAddressGeocodingServiceTest {

  private HttpServer server;

  @AfterEach
  void tearDown() {
    if (server != null) {
      server.stop(0);
    }
  }

  @Test
  @DisplayName("주소 변환 실패 로그에 원문 주소나 요청 URI를 남기지 않는다")
  void failureLogDoesNotExposeAddressOrQuery(CapturedOutput output) throws Exception {
    server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext(
        "/v2/local/search/address.json",
        exchange -> {
          exchange.sendResponseHeaders(500, -1);
          exchange.close();
        });
    server.start();
    KakaoAddressGeocodingService service =
        new KakaoAddressGeocodingService(
            RestClient.builder(), "http://localhost:" + server.getAddress().getPort(), "test-key");
    String privateAddress = "서울특별시 비공개구 민감로 123-45 1201호";

    assertThat(service.findCoordinates(privateAddress)).isEmpty();

    assertThat(output).contains("Property address geocoding failed; type=");
    assertThat(output).doesNotContain(privateAddress, "query=", "/v2/local/search/address.json");
  }
}
