package org.example.petjari.model;

import java.util.List;

public record PropertyRecommendationResponse(
    RecommendationProfile profile, List<PropertyRecommendation> recommendations) {}
