package org.example.petjari.service;

import jakarta.annotation.PreDestroy;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
public class PropertyImageStorageService {

  private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
  private static final Map<String, String> EXTENSIONS_BY_CONTENT_TYPE =
      Map.of(
          "image/jpeg", ".jpg",
          "image/png", ".png",
          "image/webp", ".webp",
          "image/gif", ".gif");
  private static final Set<String> ALLOWED_EXTENSIONS =
      Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");

  private final S3Client s3Client;
  private final String bucket;
  private final String publicBaseUrl;
  private final String keyPrefix;

  PropertyImageStorageService(
      S3Client s3Client, String bucket, String publicBaseUrl, String keyPrefix) {
    this.s3Client = s3Client;
    this.bucket = trimToEmpty(bucket);
    this.publicBaseUrl = trimTrailingSlash(publicBaseUrl);
    this.keyPrefix = trimSlashes(StringUtils.hasText(keyPrefix) ? keyPrefix : "properties");
  }

  @Autowired
  public PropertyImageStorageService(
      @Value("${petjari.upload.s3.bucket:}") String bucket,
      @Value("${petjari.upload.s3.region:ap-northeast-2}") String region,
      @Value("${petjari.upload.s3.public-base-url:}") String publicBaseUrl,
      @Value("${petjari.upload.s3.key-prefix:properties}") String keyPrefix,
      @Value("${AWS_ACCESS_KEY_ID:}") String accessKeyId,
      @Value("${AWS_SECRET_ACCESS_KEY:}") String secretAccessKey) {
    String resolvedRegion = StringUtils.hasText(region) ? region.trim() : "ap-northeast-2";
    this.bucket = trimToEmpty(bucket);
    this.publicBaseUrl = resolvePublicBaseUrl(publicBaseUrl, this.bucket, resolvedRegion);
    this.keyPrefix = trimSlashes(StringUtils.hasText(keyPrefix) ? keyPrefix : "properties");
    this.s3Client =
        S3Client.builder()
            .region(Region.of(resolvedRegion))
            .httpClientBuilder(UrlConnectionHttpClient.builder())
            .credentialsProvider(credentialsProvider(accessKeyId, secretAccessKey))
            .build();
  }

  public String store(MultipartFile file) {
    validateFile(file);
    validateS3Settings();

    String extension = resolveExtension(file);
    String key = keyPrefix + "/" + UUID.randomUUID() + extension;
    String contentType = resolveContentType(file, extension);
    byte[] compressedBytes = gzip(file);

    PutObjectRequest putObjectRequest =
        PutObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .contentType(contentType)
            .contentEncoding("gzip")
            .contentLength((long) compressedBytes.length)
            .build();

    try {
      s3Client.putObject(putObjectRequest, RequestBody.fromBytes(compressedBytes));
      return publicBaseUrl + "/" + key;
    } catch (SdkException e) {
      throw new IllegalStateException("S3에 사진을 업로드하지 못했습니다.", e);
    }
  }

  @PreDestroy
  public void close() {
    s3Client.close();
  }

  private void validateFile(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new IllegalArgumentException("업로드할 사진을 선택해주세요.");
    }
    if (file.getSize() > MAX_FILE_SIZE) {
      throw new IllegalArgumentException("사진은 5MB 이하만 업로드할 수 있습니다.");
    }
  }

  private byte[] gzip(MultipartFile file) {
    try {
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      try (GZIPOutputStream gzipOutput = new GZIPOutputStream(output)) {
        gzipOutput.write(file.getBytes());
      }
      return output.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException("사진 파일을 읽지 못했습니다.", e);
    }
  }

  private void validateS3Settings() {
    if (!StringUtils.hasText(bucket)) {
      throw new IllegalStateException("S3 설정이 필요합니다. PETJARI_S3_BUCKET을 확인해주세요.");
    }
  }

  private String resolveExtension(MultipartFile file) {
    String contentType = normalize(file.getContentType());
    if (EXTENSIONS_BY_CONTENT_TYPE.containsKey(contentType)) {
      return EXTENSIONS_BY_CONTENT_TYPE.get(contentType);
    }

    String originalName = file.getOriginalFilename();
    String extension =
        StringUtils.hasText(originalName) && originalName.lastIndexOf('.') >= 0
            ? originalName.substring(originalName.lastIndexOf('.')).toLowerCase(Locale.ROOT)
            : "";
    if (ALLOWED_EXTENSIONS.contains(extension)) {
      return extension;
    }
    throw new IllegalArgumentException("jpg, png, webp, gif 형식의 사진만 업로드할 수 있습니다.");
  }

  private String resolveContentType(MultipartFile file, String extension) {
    String contentType = normalize(file.getContentType());
    if (EXTENSIONS_BY_CONTENT_TYPE.containsKey(contentType)) {
      return contentType;
    }

    return switch (extension) {
      case ".jpg", ".jpeg" -> "image/jpeg";
      case ".png" -> "image/png";
      case ".webp" -> "image/webp";
      case ".gif" -> "image/gif";
      default -> "application/octet-stream";
    };
  }

  private String normalize(String value) {
    return StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : "";
  }

  private AwsCredentialsProvider credentialsProvider(String accessKeyId, String secretAccessKey) {
    if (StringUtils.hasText(accessKeyId) && StringUtils.hasText(secretAccessKey)) {
      return StaticCredentialsProvider.create(
          AwsBasicCredentials.create(accessKeyId.trim(), secretAccessKey.trim()));
    }
    return DefaultCredentialsProvider.create();
  }

  private String resolvePublicBaseUrl(String publicBaseUrl, String bucket, String region) {
    if (StringUtils.hasText(publicBaseUrl)) {
      return trimTrailingSlash(publicBaseUrl);
    }
    if (StringUtils.hasText(bucket)) {
      return "https://" + bucket + ".s3." + region + ".amazonaws.com";
    }
    return "";
  }

  private String trimToEmpty(String value) {
    return value == null ? "" : value.trim();
  }

  private String trimTrailingSlash(String value) {
    String trimmed = trimToEmpty(value);
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
  }

  private String trimSlashes(String value) {
    String trimmed = trimToEmpty(value);
    while (trimmed.startsWith("/")) {
      trimmed = trimmed.substring(1);
    }
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return StringUtils.hasText(trimmed) ? trimmed : "properties";
  }
}
