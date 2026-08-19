package org.example.petjari.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 공개 화면에 삽입할 매물 사진 URL을 서비스가 관리하는 HTTPS 호스트로 제한한다. */
@Component
public class PropertyImageUrlPolicy {

  private final Set<String> allowedHosts;

  @Autowired
  public PropertyImageUrlPolicy(
      @Value("${petjari.upload.s3.public-base-url:}") String publicBaseUrl,
      @Value("${petjari.upload.s3.bucket:}") String bucket,
      @Value("${petjari.upload.s3.region:ap-northeast-2}") String region,
      @Value("${petjari.upload.allowed-image-hosts:}") String additionalHosts,
      Environment environment) {
    Set<String> hosts = new LinkedHashSet<>();
    addUrlHost(hosts, publicBaseUrl);
    if (StringUtils.hasText(bucket)) {
      hosts.add(
          (bucket.trim() + ".s3." + normalizedRegion(region) + ".amazonaws.com")
              .toLowerCase(Locale.ROOT));
    }
    Arrays.stream(additionalHosts == null ? new String[0] : additionalHosts.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .map(PropertyImageUrlPolicy::normalizeConfiguredHost)
        .forEach(hosts::add);
    if (environment.matchesProfiles("demo")) {
      hosts.add("images.unsplash.com");
    }
    this.allowedHosts = Set.copyOf(hosts);
  }

  void validate(String imageUrl) {
    URI uri;
    try {
      uri = new URI(imageUrl);
    } catch (URISyntaxException e) {
      throw new IllegalArgumentException("올바른 매물 사진 URL을 입력해주세요.", e);
    }
    if (!"https".equalsIgnoreCase(uri.getScheme())
        || !StringUtils.hasText(uri.getHost())
        || uri.getUserInfo() != null) {
      throw new IllegalArgumentException("매물 사진은 허용된 HTTPS URL만 사용할 수 있습니다.");
    }
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    if (!allowedHosts.contains(host)) {
      throw new IllegalArgumentException("허용되지 않은 매물 사진 호스트입니다.");
    }
  }

  private static void addUrlHost(Set<String> hosts, String url) {
    if (!StringUtils.hasText(url)) {
      return;
    }
    try {
      URI uri = new URI(url.trim());
      if ("https".equalsIgnoreCase(uri.getScheme()) && StringUtils.hasText(uri.getHost())) {
        hosts.add(uri.getHost().toLowerCase(Locale.ROOT));
      }
    } catch (URISyntaxException ignored) {
      // 잘못된 운영 설정은 어떤 클라이언트 URL도 허용하지 않는 fail-closed 상태로 둔다.
    }
  }

  private static String normalizeConfiguredHost(String value) {
    if (value.contains("://")) {
      try {
        URI uri = new URI(value);
        if ("https".equalsIgnoreCase(uri.getScheme()) && StringUtils.hasText(uri.getHost())) {
          return uri.getHost().toLowerCase(Locale.ROOT);
        }
      } catch (URISyntaxException ignored) {
        // 아래의 허용되지 않는 sentinel로 정규화한다.
      }
      return "invalid-configured-image-host";
    }
    return value.toLowerCase(Locale.ROOT);
  }

  private static String normalizedRegion(String region) {
    return StringUtils.hasText(region) ? region.trim() : "ap-northeast-2";
  }
}
