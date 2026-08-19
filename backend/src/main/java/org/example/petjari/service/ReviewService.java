package org.example.petjari.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.CommunityReview;
import org.example.petjari.model.Review;
import org.example.petjari.repository.ReviewRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 매물 후기 조회/등록 비즈니스 로직. 입력 검증은 컨트롤러에서 수행한다. */
@Service
@RequiredArgsConstructor
public class ReviewService {

  private final ReviewRepository reviewRepository;

  @Transactional(readOnly = true)
  public List<Review> findByProperty(long propertyId) {
    return reviewRepository.findByPropertyId(propertyId);
  }

  @Transactional(readOnly = true)
  public List<CommunityReview> findCommunityReviews() {
    return reviewRepository.findCommunityReviews();
  }

  /** 인증 principal의 정본 {@code users.id}로 후기를 등록한다. */
  @Transactional
  public Review create(
      long propertyId, long userId, int rating, Integer petLivingRating, String content) {
    if (!reviewRepository.canReview(propertyId, userId)) {
      throw new IllegalArgumentException("거래가 완료된 채팅의 구매자만 매물 후기를 작성할 수 있습니다.");
    }
    if (reviewRepository.existsByPropertyAndUser(propertyId, userId)) {
      throw new IllegalArgumentException("이미 이 매물의 후기를 작성했습니다.");
    }
    try {
      return reviewRepository.create(propertyId, userId, rating, petLivingRating, content);
    } catch (DuplicateKeyException e) {
      // 동시 요청도 DB UNIQUE 제약으로 한 건만 허용하고 동일한 계약 오류로 변환한다.
      throw new IllegalArgumentException("이미 이 매물의 후기를 작성했습니다.", e);
    }
  }
}
