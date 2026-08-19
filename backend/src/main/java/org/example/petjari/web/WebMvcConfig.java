package org.example.petjari.web;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
  private final String[] allowedOrigins;

  public WebMvcConfig(
      @Value("${petjari.web.cors.allowed-origins:http://localhost:5173}")
          String configuredOrigins) {
    Set<String> origins =
        new LinkedHashSet<>(
            List.of(
                "http://localhost:5173",
                "http://127.0.0.1:5173",
                "https://petjari-ssafy.cloud",
                "https://www.petjari-ssafy.cloud"));
    Arrays.stream(configuredOrigins.split(","))
        .map(WebMvcConfig::normalizeOrigin)
        .filter(StringUtils::hasText)
        .forEach(origins::add);
    this.allowedOrigins = origins.toArray(String[]::new);
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry
        .addMapping("/api/**")
        .allowedOrigins(allowedOrigins)
        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
        .allowedHeaders("*")
        .allowCredentials(true);
  }

  private static String normalizeOrigin(String origin) {
    if (!StringUtils.hasText(origin)) {
      return "";
    }
    String trimmed = origin.trim();
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
  }
}
