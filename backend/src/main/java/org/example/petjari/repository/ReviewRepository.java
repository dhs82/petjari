package org.example.petjari.repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.mapper.ReviewMapper;
import org.example.petjari.model.CommunityReview;
import org.example.petjari.model.Review;
import org.example.petjari.repository.support.RowMap;
import org.example.petjari.util.PublicNameMasker;
import org.springframework.stereotype.Repository;

@Repository
public class ReviewRepository {

  private final ReviewMapper reviewMapper;

  public ReviewRepository(ReviewMapper reviewMapper) {
    this.reviewMapper = reviewMapper;
  }

  public List<Review> findByPropertyId(long propertyId) {
    return reviewMapper.findByPropertyId(propertyId).stream().map(this::mapReview).toList();
  }

  public List<CommunityReview> findCommunityReviews() {
    return reviewMapper.findCommunityReviews().stream().map(this::mapCommunityReview).toList();
  }

  public Optional<Review> findById(long id) {
    return reviewMapper.findById(id).stream().findFirst().map(this::mapReview);
  }

  public boolean canReview(long propertyId, long userId) {
    return reviewMapper.countCompletedBuyerRoom(propertyId, userId) > 0;
  }

  public boolean existsByPropertyAndUser(long propertyId, long userId) {
    return reviewMapper.countByPropertyAndUser(propertyId, userId) > 0;
  }

  public Review create(
      long propertyId, long userId, int rating, Integer petLivingRating, String content) {
    Map<String, Object> params = new HashMap<>();
    params.put("propertyId", propertyId);
    params.put("userId", userId);
    params.put("rating", rating);
    params.put("petLivingRating", petLivingRating);
    params.put("content", content);

    reviewMapper.create(params);
    long newId = ((Number) params.get("id")).longValue();
    return findById(newId)
        .orElseThrow(
            () -> new IllegalStateException("Review was created but not found: id=" + newId));
  }

  private Review mapReview(Map<String, Object> row) {
    return new Review(
        RowMap.longValue(row, "id"),
        RowMap.longValue(row, "property_id"),
        PublicNameMasker.mask(RowMap.string(row, "author_name"), "익명 사용자"),
        RowMap.intValue(row, "rating"),
        RowMap.intObject(row, "pet_living_rating"),
        RowMap.string(row, "content"),
        RowMap.timestampString(row, "created_at"));
  }

  private CommunityReview mapCommunityReview(Map<String, Object> row) {
    return new CommunityReview(
        RowMap.longValue(row, "id"),
        RowMap.longValue(row, "property_id"),
        RowMap.string(row, "property_title"),
        RowMap.string(row, "property_address"),
        PublicNameMasker.mask(RowMap.string(row, "author_name"), "익명 사용자"),
        RowMap.intValue(row, "rating"),
        RowMap.intObject(row, "pet_living_rating"),
        RowMap.string(row, "content"),
        RowMap.timestampString(row, "created_at"));
  }
}
