package org.example.petjari.model;

import java.util.List;

public record RecommendationCandidate(
    Property property,
    boolean scored,
    CategoryScores categories,
    Boolean petAllowed,
    List<String> allowedPetTypes,
    String maxPetSize,
    Integer maxPetCount,
    String calculatedAt,
    String createdAt) {}
