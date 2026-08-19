package org.example.petjari.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PetProfile;
import org.example.petjari.model.Property;
import org.example.petjari.model.PropertyRecommendation;
import org.example.petjari.model.PropertyRecommendationResponse;
import org.example.petjari.model.RecommendationCandidate;
import org.example.petjari.model.RecommendationDebug;
import org.example.petjari.model.RecommendationProfile;
import org.example.petjari.repository.RecommendationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecommendationService {

  private static final int MAX_LIMIT = 50;
  private static final int CANDIDATE_LIMIT = 500;
  private static final Set<String> ALLOWED_TRADE_TYPES = Set.of("SALE", "JEONSE", "MONTHLY_RENT");
  private static final Set<String> ALLOWED_PET_TYPES = Set.of("DOG", "CAT", "OTHER");
  private static final Set<String> ALLOWED_PET_SIZES = Set.of("ANY", "SMALL", "MEDIUM", "LARGE");

  private final RecommendationRepository recommendationRepository;
  private final FavoriteService favoriteService;
  private final PropertyViewHistoryService propertyViewHistoryService;
  private final PetFitScoreService petFitScoreService;
  private final PetFitScoreCalculator petFitScoreCalculator;
  private final PetProfileService petProfileService;

  @Transactional(readOnly = true)
  public PropertyRecommendationResponse recommend(long userId, int limit, String tradeType) {
    int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
    String tradeTypeFilter = normalizeTradeType(tradeType);
    List<Property> favoriteSignals = favoriteService.findProperties(userId);
    List<Property> recentSignals = propertyViewHistoryService.findRecentProperties(userId, 30);
    List<Property> allSignals = mergeSignals(favoriteSignals, recentSignals);
    RecommendationProfile profile = buildProfile(favoriteSignals, recentSignals, allSignals);
    PetFitWeights weights = petFitScoreService.getWeights(userId);
    PetProfile.Response petProfile = petProfileService.get(userId);

    Set<Long> excludedIds = new HashSet<>();
    favoriteSignals.stream().map(Property::id).forEach(excludedIds::add);
    recentSignals.stream().map(Property::id).forEach(excludedIds::add);

    List<RecommendationCandidate> allCandidates =
        recommendationRepository.findCandidates(CANDIDATE_LIMIT, tradeTypeFilter);
    List<RecommendationCandidate> candidates =
        allCandidates.stream()
            .filter(candidate -> !excludedIds.contains(candidate.property().id()))
            .filter(candidate -> isPolicyCompatible(candidate, petProfile))
            .toList();
    // 관심·최근 본 매물을 모두 빼면 후보가 0이 되는 경우가 있다(매물 수가 적거나 사용자가 전부 열람).
    // 빈 화면 대신 이미 본 매물이라도 다시 후보에 넣어 추천을 채운다.
    boolean fallbackToSeen = candidates.isEmpty() && !allCandidates.isEmpty();
    if (fallbackToSeen) {
      candidates =
          allCandidates.stream()
              .filter(candidate -> isPolicyCompatible(candidate, petProfile))
              .toList();
    }

    List<PropertyRecommendation> recommendations = new ArrayList<>();
    for (int index = 0; index < candidates.size(); index++) {
      RecommendationCandidate candidate = candidates.get(index);
      boolean previouslySeen = fallbackToSeen && excludedIds.contains(candidate.property().id());
      recommendations.add(
          scoreCandidate(
              candidate,
              index,
              candidates.size(),
              favoriteSignals,
              recentSignals,
              allSignals,
              profile,
              weights,
              previouslySeen));
    }

    recommendations.sort(
        Comparator.comparingDouble(PropertyRecommendation::score)
            .reversed()
            .thenComparing(
                recommendation -> recommendation.property().id(), Comparator.reverseOrder()));

    return new PropertyRecommendationResponse(
        profile, recommendations.stream().limit(safeLimit).toList());
  }

  private PropertyRecommendation scoreCandidate(
      RecommendationCandidate candidate,
      int index,
      int candidateCount,
      List<Property> favoriteSignals,
      List<Property> recentSignals,
      List<Property> allSignals,
      RecommendationProfile profile,
      PetFitWeights weights,
      boolean previouslySeen) {
    Property property = candidate.property();
    boolean coldStart = profile.coldStart();
    double favoriteSimilarity = bestSimilarity(property, favoriteSignals);
    double recentSimilarity = bestSimilarity(property, recentSignals);
    double regionSimilarity = bestRegionSimilarity(property, allSignals);
    double priceSimilarity = numericSimilarity(priceValue(property), profile.medianPrice());
    double areaSimilarity = numericSimilarity(property.areaM2(), profile.medianAreaM2());
    Double petFitScore =
        candidate.scored()
            ? petFitScoreCalculator.weightedTotal(candidate.categories(), weights)
            : null;
    double petFitRatio = petFitScore == null ? (coldStart ? 0.35 : 0.2) : petFitScore / 100.0;
    double recencyRatio =
        candidateCount <= 1 ? 1.0 : 1.0 - ((double) index / (double) (candidateCount - 1));

    double favoritePoints = coldStart ? 0 : favoriteSimilarity * 35.0;
    double recentPoints = coldStart ? 0 : recentSimilarity * 25.0;
    double regionPoints = coldStart ? 0 : regionSimilarity * 15.0;
    double pricePoints = coldStart ? 0 : priceSimilarity * 10.0;
    double areaPoints = coldStart ? 0 : areaSimilarity * 5.0;
    double petFitPoints = petFitRatio * (coldStart ? 80.0 : 10.0);
    double recencyPoints = coldStart ? recencyRatio * 20.0 : 0.0;
    double score =
        round(
            favoritePoints
                + recentPoints
                + regionPoints
                + pricePoints
                + areaPoints
                + petFitPoints
                + recencyPoints);

    RecommendationDebug debug =
        new RecommendationDebug(
            round(favoriteSimilarity),
            round(recentSimilarity),
            round(regionSimilarity),
            round(priceSimilarity),
            round(areaSimilarity),
            petFitScore == null ? null : round(petFitScore),
            round(favoritePoints),
            round(recentPoints),
            round(regionPoints),
            round(pricePoints),
            round(areaPoints),
            round(petFitPoints),
            round(recencyPoints),
            favoriteSignals.size(),
            recentSignals.size(),
            profile.topRegion(),
            profile.topTradeType(),
            profile.topPropertyType());

    return new PropertyRecommendation(
        property,
        score,
        (int) Math.round(Math.min(100.0, score)),
        reasons(property, debug, coldStart, previouslySeen),
        debug);
  }

  private List<String> reasons(
      Property property, RecommendationDebug debug, boolean coldStart, boolean previouslySeen) {
    List<String> reasons = new ArrayList<>();
    if (previouslySeen) {
      reasons.add("이미 보거나 관심 둔 매물이지만 조건에 맞아 다시 추천");
    }
    if (coldStart) {
      reasons.add("최근/관심 기록이 없어 펫 적합도와 최신 등록순으로 추천");
    }
    if (debug.favoriteSimilarity() >= 0.45) {
      reasons.add("관심 매물과 거래유형·지역·가격대가 비슷함");
    }
    if (debug.recentSimilarity() >= 0.45) {
      reasons.add("최근 본 매물과 유사함");
    }
    if (debug.regionSimilarity() >= 0.65) {
      reasons.add("자주 본 지역과 같은 생활권");
    }
    if (debug.priceSimilarity() >= 0.7) {
      reasons.add("선호 가격대와 가까움");
    }
    if (debug.areaSimilarity() >= 0.7) {
      reasons.add("선호 면적대와 가까움");
    }
    if (debug.petFitScore() != null && debug.petFitScore() >= 70) {
      reasons.add("펫 적합도 점수가 높은 편");
    }
    if (reasons.isEmpty()) {
      reasons.add("판매중 매물 중 조건 유사도가 상대적으로 높음");
    }
    reasons.add(propertyTypeLabel(property.propertyType()));
    return reasons.stream().distinct().limit(5).toList();
  }

  private RecommendationProfile buildProfile(
      List<Property> favoriteSignals, List<Property> recentSignals, List<Property> allSignals) {
    boolean coldStart = favoriteSignals.isEmpty() && recentSignals.isEmpty();
    Map<String, Double> regionWeights = new HashMap<>();
    Map<String, Double> tradeWeights = new HashMap<>();
    Map<String, Double> typeWeights = new HashMap<>();
    List<Long> prices = new ArrayList<>();
    List<Double> areas = new ArrayList<>();

    addSignals(favoriteSignals, 3.0, regionWeights, tradeWeights, typeWeights, prices, areas);
    addSignals(recentSignals, 1.0, regionWeights, tradeWeights, typeWeights, prices, areas);

    return new RecommendationProfile(
        favoriteSignals.size(),
        recentSignals.size(),
        topKey(regionWeights),
        topKey(tradeWeights),
        topKey(typeWeights),
        medianLong(prices),
        medianDouble(areas),
        coldStart || allSignals.isEmpty());
  }

  private void addSignals(
      List<Property> signals,
      double weight,
      Map<String, Double> regionWeights,
      Map<String, Double> tradeWeights,
      Map<String, Double> typeWeights,
      List<Long> prices,
      List<Double> areas) {
    for (Property property : signals) {
      addWeight(regionWeights, regionKey(property), weight);
      addWeight(tradeWeights, property.tradeType(), weight);
      addWeight(typeWeights, property.propertyType(), weight);
      Long price = priceValue(property);
      if (price != null && price > 0) {
        prices.add(price);
      }
      if (property.areaM2() != null && property.areaM2() > 0) {
        areas.add(property.areaM2());
      }
    }
  }

  private List<Property> mergeSignals(
      List<Property> favoriteSignals, List<Property> recentSignals) {
    Map<Long, Property> merged = new java.util.LinkedHashMap<>();
    favoriteSignals.forEach(property -> merged.put(property.id(), property));
    recentSignals.forEach(property -> merged.putIfAbsent(property.id(), property));
    return new ArrayList<>(merged.values());
  }

  /** 허용이 확인된 정책만 후보로 유지하고, 종류·크기·마릿수가 사용자 프로필과 충돌하면 제외한다. */
  private boolean isPolicyCompatible(
      RecommendationCandidate candidate, PetProfile.Response profile) {
    if (!Boolean.TRUE.equals(candidate.petAllowed())) {
      return false;
    }
    if (candidate.maxPetCount() == null
        || candidate.maxPetCount() < 1
        || candidate.maxPetCount() > 20) {
      return false;
    }
    if (candidate.allowedPetTypes() == null
        || candidate.allowedPetTypes().isEmpty()
        || candidate.allowedPetTypes().stream()
            .anyMatch(type -> !ALLOWED_PET_TYPES.contains(type))) {
      return false;
    }
    if (!ALLOWED_PET_SIZES.contains(candidate.maxPetSize())) {
      return false;
    }
    if (profile.primaryPetType() == null) {
      return true;
    }
    if (!supportsPetType(candidate.allowedPetTypes(), profile.primaryPetType())) {
      return false;
    }
    if (!supportsPetSize(candidate.maxPetSize(), profile.petSize())) {
      return false;
    }
    return profile.petCount() <= candidate.maxPetCount();
  }

  private boolean supportsPetType(List<String> allowed, String primaryType) {
    return switch (primaryType) {
      case "DOG" -> allowed.contains("DOG");
      case "CAT" -> allowed.contains("CAT");
      case "BOTH" -> allowed.contains("DOG") && allowed.contains("CAT");
      case "OTHER" -> allowed.contains("OTHER");
      default -> true;
    };
  }

  private boolean supportsPetSize(String maximum, String actual) {
    if (maximum == null || actual == null || "ANY".equals(maximum)) {
      return true;
    }
    if ("MIXED".equals(actual)) {
      return false;
    }
    Map<String, Integer> rank = Map.of("SMALL", 1, "MEDIUM", 2, "LARGE", 3);
    return rank.getOrDefault(actual, 0) <= rank.getOrDefault(maximum, 0);
  }

  private double bestSimilarity(Property candidate, List<Property> signals) {
    return signals.stream().mapToDouble(signal -> similarity(candidate, signal)).max().orElse(0.0);
  }

  private double similarity(Property candidate, Property signal) {
    double score = 0;
    if (Objects.equals(candidate.tradeType(), signal.tradeType())) {
      score += 0.22;
    }
    if (Objects.equals(candidate.propertyType(), signal.propertyType())) {
      score += 0.22;
    }
    score += regionSimilarity(candidate, signal) * 0.22;
    score += numericSimilarity(priceValue(candidate), priceValue(signal)) * 0.22;
    score += numericSimilarity(candidate.areaM2(), signal.areaM2()) * 0.12;
    return Math.min(1.0, score);
  }

  private double bestRegionSimilarity(Property candidate, List<Property> signals) {
    return signals.stream()
        .mapToDouble(signal -> regionSimilarity(candidate, signal))
        .max()
        .orElse(0.0);
  }

  private double regionSimilarity(Property candidate, Property signal) {
    if (Objects.equals(regionKey(candidate), regionKey(signal))) {
      return 1.0;
    }
    if (Objects.equals(candidate.sido(), signal.sido())
        && Objects.equals(candidate.sigungu(), signal.sigungu())) {
      return 0.7;
    }
    if (Objects.equals(candidate.sido(), signal.sido())) {
      return 0.35;
    }
    return 0.0;
  }

  private double numericSimilarity(Number candidateValue, Number targetValue) {
    if (candidateValue == null || targetValue == null) {
      return 0.0;
    }
    double candidate = Math.abs(candidateValue.doubleValue());
    double target = Math.abs(targetValue.doubleValue());
    if (candidate == 0 && target == 0) {
      return 1.0;
    }
    double max = Math.max(candidate, target);
    if (max == 0) {
      return 0.0;
    }
    return Math.max(0.0, Math.min(candidate, target) / max);
  }

  private Long priceValue(Property property) {
    if ("SALE".equals(property.tradeType())) {
      return property.saleAmount();
    }
    return property.depositAmount();
  }

  private String regionKey(Property property) {
    return new LinkedHashSet<>(
            List.of(
                nullToBlank(property.sido()),
                nullToBlank(property.sigungu()),
                nullToBlank(property.eupmyeondong())))
        .stream()
            .filter(value -> !value.isBlank())
            .reduce((left, right) -> left + " " + right)
            .orElse(null);
  }

  private void addWeight(Map<String, Double> weights, String key, double weight) {
    if (key == null || key.isBlank()) {
      return;
    }
    weights.merge(key, weight, Double::sum);
  }

  private String topKey(Map<String, Double> weights) {
    return weights.entrySet().stream()
        .max(Map.Entry.comparingByValue())
        .map(Map.Entry::getKey)
        .orElse(null);
  }

  private Long medianLong(List<Long> values) {
    if (values.isEmpty()) {
      return null;
    }
    List<Long> sorted = values.stream().sorted().toList();
    return sorted.get(sorted.size() / 2);
  }

  private Double medianDouble(List<Double> values) {
    if (values.isEmpty()) {
      return null;
    }
    List<Double> sorted = values.stream().sorted().toList();
    return sorted.get(sorted.size() / 2);
  }

  private String propertyTypeLabel(String propertyType) {
    return switch (nullToBlank(propertyType)) {
      case "APARTMENT" -> "아파트";
      case "OFFICETEL" -> "오피스텔";
      case "VILLA" -> "빌라";
      case "HOUSE" -> "주택";
      case "ROOM" -> "원룸";
      default -> "매물";
    };
  }

  private String normalizeTradeType(String tradeType) {
    if (tradeType == null) {
      return null;
    }
    String normalized = tradeType.trim().toUpperCase();
    return ALLOWED_TRADE_TYPES.contains(normalized) ? normalized : null;
  }

  private String nullToBlank(String value) {
    return value == null ? "" : value;
  }

  private double round(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
