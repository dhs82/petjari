package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

@ExtendWith(MockitoExtension.class)
class PropertyImageStorageServiceTest {

  @Mock private S3Client s3Client;

  @Test
  @DisplayName("S3에 업로드하는 매물 이미지는 gzip으로 압축하고 Content-Encoding을 설정한다")
  void storeUploadsGzippedObject() throws IOException {
    byte[] originalBytes = "sample property image bytes".getBytes(StandardCharsets.UTF_8);
    MockMultipartFile file =
        new MockMultipartFile("file", "living-room.png", "image/png", originalBytes);
    PropertyImageStorageService service =
        new PropertyImageStorageService(
            s3Client, "petjari-bucket", "https://cdn.example.com/images/", "properties");

    when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().build());

    String imageUrl = service.store(file);

    ArgumentCaptor<PutObjectRequest> requestCaptor =
        ArgumentCaptor.forClass(PutObjectRequest.class);
    ArgumentCaptor<RequestBody> bodyCaptor = ArgumentCaptor.forClass(RequestBody.class);
    verify(s3Client).putObject(requestCaptor.capture(), bodyCaptor.capture());

    PutObjectRequest request = requestCaptor.getValue();
    byte[] uploadedBytes = bodyCaptor.getValue().contentStreamProvider().newStream().readAllBytes();

    assertThat(imageUrl).startsWith("https://cdn.example.com/images/properties/");
    assertThat(imageUrl).endsWith(".png");
    assertThat(request.bucket()).isEqualTo("petjari-bucket");
    assertThat(request.key()).startsWith("properties/");
    assertThat(request.key()).endsWith(".png");
    assertThat(request.contentType()).isEqualTo("image/png");
    assertThat(request.contentEncoding()).isEqualTo("gzip");
    assertThat(request.contentLength()).isEqualTo(uploadedBytes.length);
    assertThat(gunzip(uploadedBytes)).isEqualTo(originalBytes);
  }

  private byte[] gunzip(byte[] bytes) throws IOException {
    try (GZIPInputStream input = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
      return input.readAllBytes();
    }
  }
}
