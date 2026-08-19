package org.example.petjari.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.example.petjari.model.NewsArticle;
import org.junit.jupiter.api.Test;

class NewsRssParserTest {

  @Test
  void parseGoogleNewsRssItems() {
    String rss =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss xmlns:media="http://search.yahoo.com/mrss/">
          <channel>
            <item>
              <title><![CDATA[서울 전세 매물 감소세, 실수요자 부담 확대 - 매일경제]]></title>
              <link>https://news.google.com/rss/articles/first</link>
              <source url="https://www.mk.co.kr">매일경제</source>
              <media:thumbnail url="https://img.example.com/first.jpg" />
            </item>
            <item>
              <title><![CDATA[공시가격 상승 영향으로 보유세 부담 증가 전망 - 조선비즈]]></title>
              <link>https://news.google.com/rss/articles/second</link>
              <source url="https://biz.chosun.com">조선비즈</source>
            </item>
          </channel>
        </rss>
        """;

    List<NewsArticle> articles = NewsRssParser.parse(rss, 10);

    assertThat(articles).hasSize(2);
    assertThat(articles.get(0).getTitle()).isEqualTo("서울 전세 매물 감소세, 실수요자 부담 확대");
    assertThat(articles.get(0).getPress()).isEqualTo("매일경제");
    assertThat(articles.get(0).getLink()).isEqualTo("https://news.google.com/rss/articles/first");
    assertThat(articles.get(0).getImageUrl()).isEqualTo("https://img.example.com/first.jpg");
  }

  @Test
  void parseRespectsLimit() {
    String rss =
        """
        <rss>
          <channel>
            <item><title>첫 번째 기사</title><link>https://example.com/1</link></item>
            <item><title>두 번째 기사</title><link>https://example.com/2</link></item>
          </channel>
        </rss>
        """;

    List<NewsArticle> articles = NewsRssParser.parse(rss, 1);

    assertThat(articles).hasSize(1);
    assertThat(articles.get(0).getPress()).isEqualTo("example.com");
  }

  @Test
  void parseImageUrlFromMediaContentAndEnclosure() {
    String rss =
        """
        <rss xmlns:media="http://search.yahoo.com/mrss/">
          <channel>
            <item>
              <title>첫 번째 기사</title>
              <link>https://example.com/1</link>
              <media:content url="https://img.example.com/content.jpg" medium="image" />
            </item>
            <item>
              <title>두 번째 기사</title>
              <link>https://example.com/2</link>
              <enclosure url="https://img.example.com/enclosure.png" type="image/png" />
            </item>
          </channel>
        </rss>
        """;

    List<NewsArticle> articles = NewsRssParser.parse(rss, 10);

    assertThat(articles).hasSize(2);
    assertThat(articles.get(0).getImageUrl()).isEqualTo("https://img.example.com/content.jpg");
    assertThat(articles.get(1).getImageUrl()).isEqualTo("https://img.example.com/enclosure.png");
  }

  @Test
  void parseIgnoresGoogleNewsDefaultThumbnail() {
    String rss =
        """
<rss xmlns:media="http://search.yahoo.com/mrss/">
  <channel>
    <item>
      <title>부동산 뉴스 - 신문사</title>
      <link>https://news.google.com/rss/articles/example</link>
      <media:thumbnail url="https://lh3.googleusercontent.com/J6_coFbogxhRI9iM864NL_liGXvsQp2AupsKei7z0cNNfDvGUmWUy20nuUhkREQyrpY4bEeIBuc=s0-w300" />
    </item>
  </channel>
</rss>
""";

    List<NewsArticle> articles = NewsRssParser.parse(rss, 10);

    assertThat(articles).hasSize(1);
    assertThat(articles.get(0).getImageUrl()).isNull();
  }
}
