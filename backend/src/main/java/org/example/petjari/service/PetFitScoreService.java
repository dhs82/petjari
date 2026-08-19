package org.example.petjari.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.FacilityCounts;
import org.example.petjari.model.PetFitScore;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.ScoredProperty;
import org.example.petjari.repository.PetFitScoreRepository;
import org.example.petjari.repository.PetFitScoreRepository.StoredScore;
import org.example.petjari.util.JsonSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 펫 적합도 점수 산정·조회·가중치 관리. */
@Service
@RequiredArgsConstructor
public class PetFitScoreService {

  private static final Logger log = LoggerFactory.getLogger(PetFitScoreService.class);

  /** 카테고리 키/라벨(표시 순서 고정). */
  private static final List<String[]> CATEGORIES =
      List.of(
          new String[] {"access", "엘리베이터·출입 편의"},
          new String[] {"petMobilitySafety", "반려동물 이동·안전"},
          new String[] {"veterinary", "동물병원 접근"},
          new String[] {"walkingParks", "산책로·공원"},
          new String[] {"dailyConvenience", "생활 편의"},
          new String[] {"petServices", "반려동물 서비스"},
          new String[] {"transit", "대중교통"});

  private final PetFitScoreRepository repository;
  private final PetFitScoreCalculator calculator;

  /**
   * 매물의 카테고리 객관 점수를 (재)계산해 저장한다. 좌표가 없으면 주변 시설 점수는 0.
   *
   * <p>점수는 파생 보강 데이터다. 점수 산정 실패가 매물 등록/수정을 막아서는 안 되므로 fail-soft(예외를 삼키고 경고 로그)한다. 트랜잭션 내부에서 잡아 바깥
   * 트랜잭션이 rollback-only로 오염되지 않게 한다.
   */
  @Transactional
  public void recalculate(long propertyId) {
    try {
      PropertyForm.PetPolicyInput petPolicy = repository.findPetPolicy(propertyId);
      Optional<double[]> coordinates = repository.findCoordinates(propertyId);
      FacilityCounts counts =
          coordinates
              .map(c -> repository.countNearby(c[0], c[1], PetFitScoreCalculator.NEARBY_RADIUS_KM))
              .orElse(new FacilityCounts(0, 0, 0, 0, 0));

      CategoryScores scores = calculator.categoryScores(petPolicy, counts);
      double defaultTotal = calculator.weightedTotal(scores, PetFitWeights.DEFAULT);
      String grade = calculator.grade(defaultTotal);

      repository.saveScores(propertyId, scores, defaultTotal, grade, detailJson(counts));
      log.info(
          "Pet-fit score recalculated: propertyId={}, defaultTotal={}", propertyId, defaultTotal);
    } catch (Exception e) {
      log.warn(
          "Pet-fit score recalculation skipped for propertyId={}: {}", propertyId, e.getMessage());
    }
  }

  /** 로그인 사용자의 가중치를 적용한 개인화 점수. */
  @Transactional(readOnly = true)
  public PetFitScore getScoreForUser(long propertyId, long userId) {
    return buildScore(propertyId, repository.findWeights(userId));
  }

  /** 가중치를 직접 받아 적용한 점수(비로그인/미리보기). null이면 기본 가중치. */
  @Transactional(readOnly = true)
  public PetFitScore getScore(long propertyId, PetFitWeights weights) {
    return buildScore(propertyId, weights == null ? PetFitWeights.DEFAULT : weights);
  }

  /** 모든 ACTIVE 매물의 점수를 재계산한다(배치 적재 후 일괄 갱신용). 반영된 매물 수를 반환. */
  @Transactional
  public int recalculateAll() {
    List<Long> ids = repository.findActivePropertyIds();
    for (Long id : ids) {
      recalculate(id);
    }
    log.info("Pet-fit scores recalculated for {} properties", ids.size());
    return ids.size();
  }

  /**
   * 지역 필터로 매물(+실거래가) 카테고리 점수 목록 조회. 개인화 종합점수는 프론트가 가중치로 계산.
   *
   * @param sidoCode 실거래가 필터용 시도 2자리 코드(실거래엔 시도 컬럼이 없어 sigungu_cd 앞 2자리로 한정)
   * @param sigunguCode 실거래가 필터용 시군구 5자리 코드(동명만으로 거르면 타 지역 동명 중복이 섞이므로 함께 적용)
   * @param include "properties"(매물만) | "deals"(실거래가만) | "all"(둘 다, 기본)
   */
  @Transactional(readOnly = true)
  public List<ScoredProperty> searchScoredProperties(
      String sido,
      String sigungu,
      String sidoCode,
      String sigunguCode,
      String eupmyeondong,
      int limit,
      String include) {
    String mode = (include == null || include.isBlank()) ? "all" : include.trim();
    boolean wantProperties = "properties".equals(mode) || "all".equals(mode);
    boolean wantDeals = "deals".equals(mode) || "all".equals(mode);

    List<ScoredProperty> result = new ArrayList<>();
    if (wantProperties) {
      result.addAll(repository.findScoredProperties(sido, sigungu, eupmyeondong, limit));
    }
    if (wantDeals) {
      result.addAll(repository.findScoredDeals(sidoCode, sigunguCode, eupmyeondong, limit));
    }
    return result;
  }

  /** 사용자 가중치 조회(없으면 기본값). */
  @Transactional(readOnly = true)
  public PetFitWeights getWeights(long userId) {
    return repository.findWeights(userId);
  }

  /** 사용자 가중치 저장. */
  @Transactional
  public PetFitWeights saveWeights(long userId, PetFitWeights weights) {
    PetFitWeights safe = weights == null ? PetFitWeights.DEFAULT : weights;
    repository.saveWeights(userId, safe);
    return safe;
  }

  private PetFitScore buildScore(long propertyId, PetFitWeights weights) {
    PropertyForm.PetPolicyInput policy = repository.findPetPolicy(propertyId);
    Optional<StoredScore> stored = repository.findScores(propertyId);
    if (policy != null && Boolean.FALSE.equals(policy.petAllowed())) {
      CategoryScores zero = new CategoryScores(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
      return new PetFitScore(
          propertyId,
          stored.isPresent(),
          0.0,
          "F",
          "INCOMPATIBLE",
          weights,
          categories(zero, weights),
          stored.map(StoredScore::calculatedAt).orElse(null));
    }
    if (stored.isEmpty()) {
      return PetFitScore.notCalculated(propertyId, weights);
    }
    CategoryScores scores = stored.get().categories();
    double total = calculator.weightedTotal(scores, weights);
    String grade = calculator.grade(total);
    return new PetFitScore(
        propertyId,
        true,
        total,
        grade,
        policyCompatibility(policy),
        weights,
        categories(scores, weights),
        stored.get().calculatedAt());
  }

  private String policyCompatibility(PropertyForm.PetPolicyInput policy) {
    if (policy == null || policy.petAllowed() == null) {
      return "UNKNOWN";
    }
    return policy.petAllowed() ? "COMPATIBLE" : "INCOMPATIBLE";
  }

  private List<PetFitScore.Category> categories(CategoryScores scores, PetFitWeights weights) {
    Double[] values = {
      scores.access(),
      scores.petMobilitySafety(),
      scores.veterinary(),
      scores.walkingParks(),
      scores.dailyConvenience(),
      scores.petServices(),
      scores.transit()
    };
    int[] weightValues = {
      weights.access(),
      weights.petMobilitySafety(),
      weights.veterinary(),
      weights.walkingParks(),
      weights.dailyConvenience(),
      weights.petServices(),
      weights.transit()
    };
    List<PetFitScore.Category> result = new ArrayList<>(CATEGORIES.size());
    for (int i = 0; i < CATEGORIES.size(); i++) {
      String[] meta = CATEGORIES.get(i);
      result.add(
          new PetFitScore.Category(
              meta[0], meta[1], values[i], weightValues[i], values[i] != null));
    }
    return result;
  }

  private String detailJson(FacilityCounts counts) {
    Map<String, Object> detail = new LinkedHashMap<>();
    detail.put("radiusKm", PetFitScoreCalculator.NEARBY_RADIUS_KM);
    Map<String, Integer> nearby = new LinkedHashMap<>();
    nearby.put("veterinary", counts.veterinary());
    nearby.put("walkingParks", counts.walkingParks());
    nearby.put("dailyConvenience", counts.dailyConvenience());
    nearby.put("petServices", counts.petServices());
    nearby.put("transit", counts.transit());
    detail.put("nearbyCounts", nearby);
    try {
      return JsonSupport.mapper().writeValueAsString(detail);
    } catch (JsonProcessingException e) {
      log.warn("Failed to serialize score detail", e);
      return null;
    }
  }
}
