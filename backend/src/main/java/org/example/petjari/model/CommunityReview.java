package org.example.petjari.model;

/** 공개 커뮤니티 후기. {@code authorName}은 서버에서 마스킹한 표시 이름이다. */
public record CommunityReview(
    long id,
    long propertyId,
    String propertyTitle,
    String propertyAddress,
    String authorName,
    int rating,
    Integer petLivingRating,
    String content,
    String createdAt) {}
