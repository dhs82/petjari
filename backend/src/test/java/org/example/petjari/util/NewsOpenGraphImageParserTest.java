package org.example.petjari.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NewsOpenGraphImageParserTest {

  @Test
  void extractOpenGraphImageUrl() {
    String html =
        """
<html>
  <head>
    <meta property="og:title" content="기사 제목">
    <meta property="og:image" content="https://img.example.com/news.jpg?width=640&amp;height=360">
  </head>
</html>
""";

    assertThat(NewsOpenGraphImageParser.extractImageUrl(html))
        .contains("https://img.example.com/news.jpg?width=640&height=360");
  }

  @Test
  void extractTwitterImageUrl() {
    String html =
        """
        <html>
          <head>
            <meta name="twitter:image" content="https://img.example.com/twitter.png">
          </head>
        </html>
        """;

    assertThat(NewsOpenGraphImageParser.extractImageUrl(html))
        .contains("https://img.example.com/twitter.png");
  }

  @Test
  void rejectNonHttpImageUrl() {
    String html = "<meta property=\"og:image\" content=\"javascript:alert(1)\">";

    assertThat(NewsOpenGraphImageParser.extractImageUrl(html)).isEmpty();
  }

  @Test
  void extractArticleImageUrlBeforePageImageWhenMetadataMissing() {
    String html =
        """
<html>
  <head><title>News</title></head>
  <body>
    <img src="https://cdn.example.com/ad-banner.gif" alt="">
    <article>
      <img src="https://img.example.com/article-photo.jpg?width=720&amp;height=405" alt="article">
    </article>
  </body>
</html>
""";

    assertThat(NewsOpenGraphImageParser.extractImageUrl(html))
        .contains("https://img.example.com/article-photo.jpg?width=720&height=405");
  }

  @Test
  void resolveRelativeArticleImageUrlAgainstPageUrl() {
    String html =
        """
        <html>
          <body>
            <article>
              <img data-src="/images/article-photo.jpg" alt="article">
            </article>
          </body>
        </html>
        """;

    assertThat(NewsOpenGraphImageParser.extractImageUrl(html, "https://news.example.com/posts/1"))
        .contains("https://news.example.com/images/article-photo.jpg");
  }
}
