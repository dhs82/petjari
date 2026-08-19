package org.example.petjari.repository;

import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import org.example.petjari.model.NewsArticle;
import org.example.petjari.util.GoogleNewsArticleUrlResolver;
import org.example.petjari.util.NewsOpenGraphImageParser;
import org.example.petjari.util.NewsRssParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Repository
public class NewsRepository {

  private final RestClient restClient;
  private final String feedUrlTemplate;
  private final String defaultQuery;
  private final int maxResults;
  private final int imageLookupLimit;
  private final Duration cacheTtl;
  private final ConcurrentMap<String, CacheEntry> cache = new ConcurrentHashMap<>();
  private final ExecutorService imageLookupExecutor;

  public NewsRepository(
      @Value("${petjari.external.news-rss.feed-url-template}") String feedUrlTemplate,
      @Value("${petjari.external.news-rss.default-query}") String defaultQuery,
      @Value("${petjari.external.news-rss.max-results}") int maxResults,
      @Value("${petjari.external.news-rss.image-lookup-limit}") int imageLookupLimit,
      @Value("${petjari.external.news-rss.cache-ttl-seconds}") long cacheTtlSeconds,
      @Value("${petjari.external.news-rss.connect-timeout-ms}") int connectTimeoutMs,
      @Value("${petjari.external.news-rss.read-timeout-ms}") int readTimeoutMs,
      @Value("${petjari.external.news-rss.user-agent}") String userAgent) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
    requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
    this.restClient =
        RestClient.builder()
            .requestFactory(requestFactory)
            .defaultHeader("User-Agent", userAgent)
            .build();
    this.feedUrlTemplate = feedUrlTemplate;
    this.defaultQuery = defaultQuery;
    this.maxResults = maxResults;
    this.imageLookupLimit = imageLookupLimit;
    this.cacheTtl = Duration.ofSeconds(cacheTtlSeconds);
    this.imageLookupExecutor =
        Executors.newFixedThreadPool(Math.max(1, Math.min(4, imageLookupLimit)));
  }

  public List<NewsArticle> search(String keyword) {
    String query = normalizeQuery(keyword);
    CacheEntry cached = cache.get(query);
    if (cached != null && !cached.isExpired(cacheTtl)) {
      return cached.articles();
    }

    try {
      List<NewsArticle> articles = crawl(query);
      cache.put(query, new CacheEntry(Instant.now(), articles));
      return articles;
    } catch (RestClientException | IllegalStateException e) {
      log.warn("뉴스 RSS 크롤링에 실패했습니다. query={}", query, e);
      return cached == null ? List.of() : cached.articles();
    }
  }

  private List<NewsArticle> crawl(String query) {
    URI uri = buildUri(query);
    String body = restClient.get().uri(uri).retrieve().body(String.class);
    return enrichImages(NewsRssParser.parse(body, maxResults));
  }

  private List<NewsArticle> enrichImages(List<NewsArticle> articles) {
    if (imageLookupLimit <= 0 || articles.isEmpty()) {
      return articles;
    }

    return IntStream.range(0, articles.size())
        .mapToObj(index -> enrichImageAsync(index, articles.get(index)))
        .map(CompletableFuture::join)
        .toList();
  }

  private CompletableFuture<NewsArticle> enrichImageAsync(int index, NewsArticle article) {
    if (index >= imageLookupLimit || StringUtils.hasText(article.getImageUrl())) {
      return CompletableFuture.completedFuture(article);
    }

    return CompletableFuture.supplyAsync(() -> withOpenGraphImage(article), imageLookupExecutor)
        .exceptionally(
            e -> {
              log.debug("기사 대표 이미지 수집에 실패했습니다. link={}", article.getLink(), e);
              return article;
            });
  }

  private NewsArticle withOpenGraphImage(NewsArticle article) {
    URI articleUri = URI.create(article.getLink());
    URI imagePageUri = resolveImagePageUri(articleUri).orElse(articleUri);
    String html = restClient.get().uri(imagePageUri).retrieve().body(String.class);
    return NewsOpenGraphImageParser.extractImageUrl(html, imagePageUri.toString())
        .map(
            imageUrl ->
                new NewsArticle(
                    article.getId(),
                    article.getTitle(),
                    article.getPress(),
                    article.getLink(),
                    imageUrl))
        .orElse(article);
  }

  private Optional<URI> resolveImagePageUri(URI articleUri) {
    if (!isGoogleNewsArticle(articleUri)) {
      return Optional.empty();
    }

    try {
      String html = restClient.get().uri(articleUri).retrieve().body(String.class);
      return GoogleNewsArticleUrlResolver.extractRedirectToken(html)
          .flatMap(this::resolveGoogleNewsArticleUrl)
          .map(URI::create);
    } catch (IllegalArgumentException | RestClientException e) {
      log.debug("Google News 원문 URL 해석에 실패했습니다. link={}", articleUri, e);
      return Optional.empty();
    }
  }

  private Optional<String> resolveGoogleNewsArticleUrl(
      GoogleNewsArticleUrlResolver.RedirectToken token) {
    String response =
        restClient
            .post()
            .uri(URI.create(GoogleNewsArticleUrlResolver.BATCH_EXECUTE_URL))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(GoogleNewsArticleUrlResolver.buildBatchRequestBody(token))
            .retrieve()
            .body(String.class);
    return GoogleNewsArticleUrlResolver.extractResolvedArticleUrl(response);
  }

  private boolean isGoogleNewsArticle(URI uri) {
    String host = uri.getHost();
    String path = uri.getPath();
    return "news.google.com".equalsIgnoreCase(host)
        && path != null
        && (path.contains("/rss/articles/") || path.contains("/articles/"));
  }

  private URI buildUri(String query) {
    return UriComponentsBuilder.fromUriString(feedUrlTemplate)
        .buildAndExpand(Map.of("query", query))
        .encode()
        .toUri();
  }

  private String normalizeQuery(String keyword) {
    if (StringUtils.hasText(keyword)) {
      return keyword.trim();
    }
    return defaultQuery;
  }

  @PreDestroy
  void shutdownImageLookupExecutor() {
    imageLookupExecutor.shutdownNow();
  }

  private record CacheEntry(Instant fetchedAt, List<NewsArticle> articles) {
    boolean isExpired(Duration ttl) {
      return Instant.now().isAfter(fetchedAt.plus(ttl));
    }
  }
}
