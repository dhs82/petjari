package org.example.petjari.model;

import java.util.List;

public record PropertyRecommendation(
    Property property,
    double score,
    int matchPercent,
    List<String> reasons,
    RecommendationDebug debug) {}
