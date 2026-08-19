package org.example.petjari.util;

final class NewsImageUrlPolicy {

  private static final String GOOGLE_NEWS_DEFAULT_THUMBNAIL =
      "J6_coFbogxhRI9iM864NL_liGXvsQp2AupsKei7z0cNNfDvGUmWUy20nuUhkREQyrpY4bEeIBuc";

  private NewsImageUrlPolicy() {}

  static boolean isAllowed(String imageUrl) {
    if (imageUrl == null || imageUrl.isBlank()) {
      return false;
    }
    return !imageUrl.contains(GOOGLE_NEWS_DEFAULT_THUMBNAIL)
        && !imageUrl.contains("/gnews/logo/google_news_");
  }
}
