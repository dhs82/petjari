package org.example.petjari.util;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

public final class NewsOpenGraphImageParser {

  private static final Pattern META_TAG =
      Pattern.compile("<meta\\s+[^>]*>", Pattern.CASE_INSENSITIVE);
  private static final Pattern ARTICLE_TAG =
      Pattern.compile("<article\\b[^>]*>.*?</article>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
  private static final Pattern IMAGE_TAG =
      Pattern.compile("<img\\s+[^>]*>", Pattern.CASE_INSENSITIVE);
  private static final Pattern ATTRIBUTE =
      Pattern.compile(
          "([:\\w-]+)\\s*=\\s*([\"'])(.*?)\\2", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

  private NewsOpenGraphImageParser() {}

  public static Optional<String> extractImageUrl(String html) {
    return extractImageUrl(html, null);
  }

  public static Optional<String> extractImageUrl(String html, String pageUrl) {
    if (html == null || html.isBlank()) {
      return Optional.empty();
    }

    URI baseUri = safeBaseUri(pageUrl);
    Matcher matcher = META_TAG.matcher(html);
    while (matcher.find()) {
      Map<String, String> attributes = attributes(matcher.group());
      String metaName = firstNonBlank(attributes.get("property"), attributes.get("name"));
      if (!isImageMeta(metaName)) {
        continue;
      }

      String imageUrl = safeImageUrl(attributes.get("content"), baseUri);
      if (imageUrl != null) {
        return Optional.of(imageUrl);
      }
    }
    return extractBodyImageUrl(html, baseUri);
  }

  private static Optional<String> extractBodyImageUrl(String html, URI baseUri) {
    Matcher articleMatcher = ARTICLE_TAG.matcher(html);
    while (articleMatcher.find()) {
      Optional<String> imageUrl = extractImageTagUrl(articleMatcher.group(), baseUri);
      if (imageUrl.isPresent()) {
        return imageUrl;
      }
    }
    return extractImageTagUrl(html, baseUri);
  }

  private static Optional<String> extractImageTagUrl(String html, URI baseUri) {
    Matcher matcher = IMAGE_TAG.matcher(html);
    while (matcher.find()) {
      Map<String, String> attributes = attributes(matcher.group());
      String imageUrl =
          firstSafeImageUrl(
              baseUri,
              attributes.get("src"),
              attributes.get("data-src"),
              firstSrcSetUrl(attributes.get("srcset")),
              firstSrcSetUrl(attributes.get("data-srcset")));
      if (imageUrl != null) {
        return Optional.of(imageUrl);
      }
    }
    return Optional.empty();
  }

  private static Map<String, String> attributes(String tag) {
    Map<String, String> attributes = new HashMap<>();
    Matcher matcher = ATTRIBUTE.matcher(tag);
    while (matcher.find()) {
      attributes.put(matcher.group(1).toLowerCase(), HtmlUtils.htmlUnescape(matcher.group(3)));
    }
    return attributes;
  }

  private static boolean isImageMeta(String metaName) {
    return "og:image".equalsIgnoreCase(metaName)
        || "og:image:url".equalsIgnoreCase(metaName)
        || "twitter:image".equalsIgnoreCase(metaName)
        || "twitter:image:src".equalsIgnoreCase(metaName);
  }

  private static String firstSrcSetUrl(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }

    String firstCandidate = value.split(",", 2)[0].trim();
    int descriptorStart = firstCandidate.indexOf(' ');
    return descriptorStart > 0 ? firstCandidate.substring(0, descriptorStart) : firstCandidate;
  }

  private static String firstSafeImageUrl(URI baseUri, String... values) {
    for (String value : values) {
      String imageUrl = safeImageUrl(value, baseUri);
      if (imageUrl != null) {
        return imageUrl;
      }
    }
    return null;
  }

  private static String safeImageUrl(String value, URI baseUri) {
    if (value == null || value.isBlank()) {
      return null;
    }

    try {
      URI uri = URI.create(value.trim());
      if (uri.getScheme() == null && baseUri != null) {
        uri = baseUri.resolve(uri);
      }
      String scheme = uri.getScheme();
      if (("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
          && NewsImageUrlPolicy.isAllowed(uri.toString())) {
        return uri.toString();
      }
    } catch (IllegalArgumentException e) {
      return null;
    }
    return null;
  }

  private static URI safeBaseUri(String pageUrl) {
    if (pageUrl == null || pageUrl.isBlank()) {
      return null;
    }

    try {
      URI uri = URI.create(pageUrl.trim());
      String scheme = uri.getScheme();
      if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
        return uri;
      }
    } catch (IllegalArgumentException e) {
      return null;
    }
    return null;
  }

  private static String firstNonBlank(String... values) {
    for (String value : values) {
      if (value != null && !value.isBlank()) {
        return value;
      }
    }
    return null;
  }
}
