package org.example.petjari.model;

public record RecommendationProfile(
    int favoriteCount,
    int recentCount,
    String topRegion,
    String topTradeType,
    String topPropertyType,
    Long medianPrice,
    Double medianAreaM2,
    boolean coldStart) {}
