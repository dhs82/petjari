package org.example.petjari.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.ReviewMapper;
import org.example.petjari.model.CommunityReview;
import org.example.petjari.model.Review;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReviewRepositoryMaskingTest {

  private final ReviewMapper mapper = mock(ReviewMapper.class);
  private final ReviewRepository repository = new ReviewRepository(mapper);

  @Test
  @DisplayName("매물 후기 API의 작성자 이름을 마스킹하고 빈 이름은 익명으로 표시한다")
  void masksPropertyReviewAuthorNames() {
    when(mapper.findByPropertyId(10L))
        .thenReturn(List.of(reviewRow(1L, "홍길동"), reviewRow(2L, " ")));
    when(mapper.findById(3L)).thenReturn(List.of(reviewRow(3L, "김철")));

    List<Review> reviews = repository.findByPropertyId(10L);
    Review detail = repository.findById(3L).orElseThrow();

    assertThat(reviews).extracting(Review::authorName).containsExactly("홍*동", "익명 사용자");
    assertThat(detail.authorName()).isEqualTo("김*");
  }

  @Test
  @DisplayName("커뮤니티 후기 API의 작성자 이름도 같은 정책으로 마스킹한다")
  void masksCommunityReviewAuthorNames() {
    when(mapper.findCommunityReviews())
        .thenReturn(List.of(communityRow(1L, "남궁민수"), communityRow(2L, null)));

    List<CommunityReview> reviews = repository.findCommunityReviews();

    assertThat(reviews).extracting(CommunityReview::authorName).containsExactly("남**수", "익명 사용자");
  }

  private static Map<String, Object> reviewRow(long id, String authorName) {
    Map<String, Object> row = baseRow(id, authorName);
    row.put("property_id", 10L);
    return row;
  }

  private static Map<String, Object> communityRow(long id, String authorName) {
    Map<String, Object> row = reviewRow(id, authorName);
    row.put("property_title", "반려생활 테스트 매물");
    row.put("property_address", "서울특별시 송파구");
    return row;
  }

  private static Map<String, Object> baseRow(long id, String authorName) {
    Map<String, Object> row = new HashMap<>();
    row.put("id", id);
    row.put("author_name", authorName);
    row.put("rating", 5);
    row.put("pet_living_rating", 4);
    row.put("content", "반려동물과 살기 좋아요.");
    return row;
  }
}
