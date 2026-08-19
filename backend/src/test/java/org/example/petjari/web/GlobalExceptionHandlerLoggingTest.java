package org.example.petjari.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerLoggingTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void dataIntegrityLogDoesNotContainDriverMessageOrSensitiveSql(CapturedOutput output) {
    String sensitive = "private@example.com INSERT INTO users";

    handler.handleDataIntegrity(
        new DataIntegrityViolationException("outer " + sensitive, new RuntimeException(sensitive)));

    assertThat(output)
        .doesNotContain(sensitive)
        .contains("Data integrity constraint rejected request");
  }

  @Test
  void unexpectedErrorLogDoesNotContainMessageOrStackValues(CapturedOutput output) {
    String sensitive = "서울시 비공개 주거 주소?email=private@example.com";

    handler.handleUnexpected(new IllegalStateException(sensitive));

    assertThat(output).doesNotContain(sensitive).contains("Unhandled server error");
  }
}
