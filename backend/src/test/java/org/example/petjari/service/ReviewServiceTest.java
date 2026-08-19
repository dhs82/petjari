package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.example.petjari.model.Review;
import org.example.petjari.repository.ReviewRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

  @Mock private ReviewRepository reviewRepository;
  @InjectMocks private ReviewService reviewService;

  @Test
  @DisplayName("인증 principal의 정본 users id로 후기를 등록한다")
  void create_usesPersistedUserId_thenDelegates() {
    // given
    Review persisted =
        new Review(10L, 5L, "홍길동", 4, 3, "발코니 안전 설비가 잘 되어 있어요", "2026-06-01 12:00:00");
    when(reviewRepository.canReview(5L, 77L)).thenReturn(true);
    when(reviewRepository.create(5L, 77L, 4, 3, "발코니 안전 설비가 잘 되어 있어요")).thenReturn(persisted);

    // when
    Review result = reviewService.create(5L, 77L, 4, 3, "발코니 안전 설비가 잘 되어 있어요");

    // then
    assertThat(result).isEqualTo(persisted);
    verify(reviewRepository).create(5L, 77L, 4, 3, "발코니 안전 설비가 잘 되어 있어요");
  }

  @Test
  @DisplayName("완료된 채팅의 구매자가 아니면 매물 후기를 작성할 수 없다")
  void create_requiresCompletedBuyerRoom() {
    assertThatThrownBy(() -> reviewService.create(5L, 77L, 4, 3, "후기"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("거래가 완료된 채팅의 구매자만 매물 후기를 작성할 수 있습니다.");

    verify(reviewRepository, never()).create(eq(5L), eq(77L), eq(4), eq(3), eq("후기"));
  }

  @Test
  @DisplayName("같은 사용자는 한 매물에 후기를 한 번만 작성할 수 있다")
  void create_rejectsDuplicateReview() {
    when(reviewRepository.canReview(5L, 77L)).thenReturn(true);
    when(reviewRepository.existsByPropertyAndUser(5L, 77L)).thenReturn(true);

    assertThatThrownBy(() -> reviewService.create(5L, 77L, 4, 3, "두 번째 후기"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("이미 이 매물의 후기를 작성했습니다.");

    verify(reviewRepository, never()).create(eq(5L), eq(77L), eq(4), eq(3), eq("두 번째 후기"));
  }

  @Test
  @DisplayName("동시 중복 INSERT도 동일한 중복 후기 오류로 변환한다")
  void create_translatesConcurrentDuplicate() {
    when(reviewRepository.canReview(5L, 77L)).thenReturn(true);
    when(reviewRepository.create(5L, 77L, 4, 3, "동시 후기"))
        .thenThrow(new DuplicateKeyException("uk_reviews_property_user"));

    assertThatThrownBy(() -> reviewService.create(5L, 77L, 4, 3, "동시 후기"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("이미 이 매물의 후기를 작성했습니다.");
  }

  @Test
  @DisplayName("전체 후기 목록 조회는 저장소에 위임한다")
  void findCommunityReviews_delegates() {
    // given
    when(reviewRepository.findCommunityReviews()).thenReturn(java.util.List.of());

    // when
    reviewService.findCommunityReviews();

    // then
    verify(reviewRepository).findCommunityReviews();
  }

  @Test
  @DisplayName("매물 후기 목록 조회는 저장소에 위임한다")
  void findByProperty_delegates() {
    // given
    when(reviewRepository.findByPropertyId(5L)).thenReturn(java.util.List.of());

    // when
    reviewService.findByProperty(5L);

    // then
    verify(reviewRepository).findByPropertyId(eq(5L));
  }
}
