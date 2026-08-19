package org.example.petjari.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GoogleNewsArticleUrlResolverTest {

  @Test
  void extractRedirectTokenFromGoogleNewsHtml() {
    String html =
        """
        <c-wiz>
          <div
            data-n-a-id="CBMiExample"
            data-n-a-ts="1782114845"
            data-n-a-sg="AVvZt1Example">
          </div>
        </c-wiz>
        """;

    assertThat(GoogleNewsArticleUrlResolver.extractRedirectToken(html))
        .hasValue(
            new GoogleNewsArticleUrlResolver.RedirectToken(
                "CBMiExample", "1782114845", "AVvZt1Example"));
  }

  @Test
  void extractResolvedArticleUrlFromBatchResponse() {
    String response =
        """
)]}'

[["wrb.fr","Fbv4je","[\\"garturlres\\",\\"https://www.joongang.co.kr/article/25438621\\",1]",null,null,null,"generic"]]
""";

    assertThat(GoogleNewsArticleUrlResolver.extractResolvedArticleUrl(response))
        .contains("https://www.joongang.co.kr/article/25438621");
  }
}
