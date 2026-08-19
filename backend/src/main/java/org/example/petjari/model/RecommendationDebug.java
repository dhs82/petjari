package org.example.petjari.model;

public record RecommendationDebug(
    double favoriteSimilarity,
    double recentSimilarity,
    double regionSimilarity,
    double priceSimilarity,
    double areaSimilarity,
    Double petFitScore,
    double favoritePoints,
    double recentPoints,
    double regionPoints,
    double pricePoints,
    double areaPoints,
    double petFitPoints,
    double recencyPoints,
    int favoriteSignalCount,
    int recentSignalCount,
    String topRegion,
    String topTradeType,
    String topPropertyType) {}
