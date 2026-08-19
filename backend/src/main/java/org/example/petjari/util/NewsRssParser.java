package org.example.petjari.util;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.xml.parsers.DocumentBuilderFactory;
import org.example.petjari.model.NewsArticle;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public final class NewsRssParser {

  private NewsRssParser() {}

  public static List<NewsArticle> parse(String body, int limit) {
    if (body == null || body.isBlank() || limit <= 0) {
      return List.of();
    }

    Document document = parseDocument(body);
    List<NewsArticle> articles = new ArrayList<>();
    NodeList items = document.getElementsByTagName("item");
    for (int i = 0; i < items.getLength() && articles.size() < limit; i++) {
      Node node = items.item(i);
      if (node instanceof Element item) {
        toArticle(item).ifPresent(articles::add);
      }
    }
    return List.copyOf(articles);
  }

  private static Optional<NewsArticle> toArticle(Element item) {
    String rawTitle = text(item, "title");
    String link = text(item, "link");
    if (isBlank(rawTitle) || isBlank(link)) {
      return Optional.empty();
    }

    String press = firstNonBlank(text(item, "source"), host(link), "뉴스");
    String title = normalizeTitle(rawTitle, press);
    String imageUrl = imageUrl(item);
    return Optional.of(new NewsArticle(stableId(title, link), title, press, link, imageUrl));
  }

  private static Document parseDocument(String body) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setExpandEntityReferences(false);
      return factory
          .newDocumentBuilder()
          .parse(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      String preview = body.substring(0, Math.min(body.length(), 300));
      throw new IllegalStateException("뉴스 RSS 파싱에 실패했습니다. body=" + preview, e);
    }
  }

  private static String normalizeTitle(String rawTitle, String press) {
    String title = rawTitle.trim();
    String pressSuffix = " - " + press;
    if (!isBlank(press) && title.endsWith(pressSuffix)) {
      return title.substring(0, title.length() - pressSuffix.length()).trim();
    }

    int suffixStart = title.lastIndexOf(" - ");
    if (suffixStart > 0 && title.length() - suffixStart <= 40) {
      return title.substring(0, suffixStart).trim();
    }
    return title;
  }

  private static long stableId(String title, String link) {
    return Integer.toUnsignedLong(Objects.hash(title, link));
  }

  private static String imageUrl(Element item) {
    String imageUrl =
        firstNonBlank(
            imageAttribute(item, "media:content"),
            imageAttribute(item, "media:thumbnail"),
            enclosureUrl(item));
    return isBlank(imageUrl) ? null : imageUrl;
  }

  private static String imageAttribute(Element item, String tagName) {
    for (Element element : elements(item, tagName)) {
      String url = safeImageUrl(element.getAttribute("url"));
      if (!isBlank(url)) {
        return url;
      }
    }
    return null;
  }

  private static String enclosureUrl(Element item) {
    for (Element element : elements(item, "enclosure")) {
      String type = element.getAttribute("type");
      if (!isBlank(type) && !type.toLowerCase().startsWith("image/")) {
        continue;
      }

      String url = safeImageUrl(element.getAttribute("url"));
      if (!isBlank(url)) {
        return url;
      }
    }
    return null;
  }

  private static List<Element> elements(Element parent, String tagName) {
    List<Element> elements = new ArrayList<>();
    collectElements(parent.getElementsByTagName(tagName), elements);

    int prefixEnd = tagName.indexOf(':');
    if (prefixEnd >= 0 && prefixEnd < tagName.length() - 1) {
      collectElements(
          parent.getElementsByTagNameNS("*", tagName.substring(prefixEnd + 1)), elements);
    }
    return elements;
  }

  private static void collectElements(NodeList nodes, List<Element> elements) {
    for (int i = 0; i < nodes.getLength(); i++) {
      Node node = nodes.item(i);
      if (node instanceof Element element && !elements.contains(element)) {
        elements.add(element);
      }
    }
  }

  private static String text(Element parent, String tagName) {
    List<Element> elements = elements(parent, tagName);
    if (elements.isEmpty()) {
      return null;
    }
    String value = elements.get(0).getTextContent();
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static String host(String link) {
    try {
      String host = URI.create(link).getHost();
      if (host == null) {
        return null;
      }
      return host.replaceFirst("^www\\.", "");
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static String firstNonBlank(String... values) {
    for (String value : values) {
      if (!isBlank(value)) {
        return value.trim();
      }
    }
    return "";
  }

  private static String safeImageUrl(String value) {
    if (isBlank(value)) {
      return null;
    }

    try {
      URI uri = URI.create(value.trim());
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

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
