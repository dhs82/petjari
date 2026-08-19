package org.example.petjari.model;

/** 매물 후기 항목. 공개 응답의 {@code authorName}은 서버에서 마스킹한 표시 이름이다. */
public record Review(
    long id,
    long propertyId,
    String authorName,
    int rating,
    Integer petLivingRating,
    String content,
    String createdAt) {}
