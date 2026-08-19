package org.example.petjari.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.repository.PricePredictionRepository;
import org.example.petjari.repository.PricePredictionRepository.RentMode;
import org.springframework.stereotype.Service;

/**
 * 가격 예측 — 비교사례(comparable sales) 방식. 같은 시군구·거래유형·유사 전용면적의 최근 실거래가로 단가(원/㎡) 분포를 구하고, 층·연식·펫 생활 설비로
 * 보정해 적정가와 신뢰구간을 추정한다. ML 모델 대신 투명한 통계+헤도닉 보정이라 근거(비교 거래)를 그대로 제시할 수 있다.
 */
@Service
@RequiredArgsConstructor
public class PricePredictionService {

  private final PricePredictionRepository repository;

  private static final Map<String, Double> PET_FEATURE_BONUS =
      Map.of(
          "엘리베이터", 1.5,
          "미끄럼 방지 바닥", 0.8,
          "발코니 안전설비", 0.8,
          "방음", 0.7,
          "반려동물 세정공간", 0.5,
          "주차가능", 1.0);

  public Map<String, Object> predict(
      String sigunguCode,
      String umdName,
      String tradeType,
      String propertyType,
      double areaM2,
      Integer floor,
      Integer buildYear,
      List<String> petFeatures) {

    String dbType = toDbType(tradeType, propertyType);
    RentMode rentMode = rentMode(tradeType);
    String label = label(tradeType);

    // 1) 비교사례 수집: 면적 ±20%, 최근 12개월. 부족하면 ±35% · 24개월 · 동 조건 완화로 확장.
    List<Map<String, Object>> comps =
        repository.comparables(
            dbType,
            sigunguCode,
            umdName,
            areaM2 * 0.8,
            areaM2 * 1.2,
            rentMode,
            LocalDate.now().minusMonths(12),
            200);
    if (comps.size() < 5) {
      comps =
          repository.comparables(
              dbType,
              sigunguCode,
              null,
              areaM2 * 0.65,
              areaM2 * 1.35,
              rentMode,
              LocalDate.now().minusMonths(24),
              200);
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("label", label);
    result.put("sampleCount", comps.size());
    if (comps.size() < 3) {
      result.put("estimate", null);
      result.put("message", "이 조건의 비교 가능한 실거래가가 부족합니다. 지역·면적을 조정해보세요.");
      return result;
    }

    // 2) 단가(원/㎡) 분포
    List<Double> perM2 = new ArrayList<>();
    List<Long> prices = new ArrayList<>();
    double sumFloor = 0;
    int floorN = 0;
    double sumYear = 0;
    int yearN = 0;
    for (Map<String, Object> c : comps) {
      double area = num(c.get("exclusive_area_m2"));
      long amount = (long) num(c.get("deal_amount"));
      if (area > 0 && amount > 0) {
        perM2.add(amount / area);
        prices.add(amount);
      }
      if (c.get("floor") != null) {
        sumFloor += num(c.get("floor"));
        floorN++;
      }
      if (c.get("build_year") != null) {
        sumYear += num(c.get("build_year"));
        yearN++;
      }
    }
    Collections.sort(perM2);
    Collections.sort(prices);
    double medianPerM2 = percentile(perM2, 50);
    double p25 = percentile(perM2, 25);
    double p75 = percentile(perM2, 75);
    long medianPrice =
        (long)
            percentile(
                prices.stream().mapToDouble(Long::doubleValue).sorted().boxed().toList(), 50);

    // 3) 보정 (층·연식·등록된 펫 생활 설비). 참고용 휴리스틱이며 별도 펫 가격 모델이 아니다.
    double avgFloor = floorN > 0 ? sumFloor / floorN : (floor == null ? 0 : floor);
    double avgYear = yearN > 0 ? sumYear / yearN : (buildYear == null ? 0 : buildYear);
    double floorAdj = floor == null || floorN == 0 ? 0 : clamp((floor - avgFloor) * 0.35, -7, 7);
    double ageAdj = buildYear == null || yearN == 0 ? 0 : clamp((buildYear - avgYear) * 0.3, -8, 8);

    List<Map<String, Object>> factors = new ArrayList<>();
    double petFeatureAdj = 0;
    if (petFeatures != null) {
      for (String feature : petFeatures) {
        Double b = PET_FEATURE_BONUS.get(feature);
        if (b != null) {
          petFeatureAdj += b;
        }
      }
    }
    petFeatureAdj = Math.min(petFeatureAdj, 4);

    double totalAdjPct = floorAdj + ageAdj + petFeatureAdj;
    long baseEstimate = Math.round(medianPerM2 * areaM2);
    long estimate = Math.round(baseEstimate * (1 + totalAdjPct / 100.0));
    long low = Math.min(Math.round(p25 * areaM2), Math.round(estimate * 0.94));
    long high = Math.max(Math.round(p75 * areaM2), Math.round(estimate * 1.06));

    // 4) 영향 요인 (전용면적은 평균 비교면적 대비 크기 프리미엄, 나머지는 보정 기여)
    double avgArea = avgFloorArea(comps);
    double sizeFactor = avgArea > 0 ? clamp((areaM2 - avgArea) / avgArea * 25.0, -15, 15) : 0;
    factors.add(factor("전용면적", round1(sizeFactor), false));
    factors.add(factor("연식", round1(ageAdj), false));
    factors.add(factor("층", round1(floorAdj), false));
    if (petFeatures != null) {
      for (String feature : petFeatures) {
        Double b = PET_FEATURE_BONUS.get(feature);
        if (b != null) {
          factors.add(factor(feature + " ★", b, true));
        }
      }
    }

    // 5) 근거 비교 거래 (면적 근접순 상위 6)
    List<Map<String, Object>> sortedByArea = new ArrayList<>(comps);
    sortedByArea.sort(
        (x, y) ->
            Double.compare(
                Math.abs(num(x.get("exclusive_area_m2")) - areaM2),
                Math.abs(num(y.get("exclusive_area_m2")) - areaM2)));
    List<Map<String, Object>> comparables = new ArrayList<>();
    for (Map<String, Object> c : sortedByArea.subList(0, Math.min(6, sortedByArea.size()))) {
      long amount = (long) num(c.get("deal_amount"));
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("aptName", c.get("apt_name"));
      row.put("areaM2", c.get("exclusive_area_m2"));
      row.put("floor", c.get("floor"));
      row.put("amount", amount);
      row.put("diffPct", round1((amount - (double) estimate) / estimate * 100.0));
      comparables.add(row);
    }

    // 6) 시세 추이 (월별 단가 × 면적)
    List<Map<String, Object>> trend = new ArrayList<>();
    for (Map<String, Object> m :
        repository.monthlyPricePerM2(
            dbType,
            sigunguCode,
            umdName,
            areaM2 * 0.8,
            areaM2 * 1.2,
            rentMode,
            LocalDate.now().minusMonths(12))) {
      Map<String, Object> t = new LinkedHashMap<>();
      t.put("ym", m.get("ym"));
      t.put("amount", Math.round(num(m.get("avg_per_m2")) * areaM2));
      trend.add(t);
    }

    double vsMarketPct = round1((estimate - (double) medianPrice) / medianPrice * 100.0);
    String evaluation = vsMarketPct < -3 ? "저렴" : vsMarketPct > 3 ? "높음" : "적정";
    int confidence = comps.size() < 5 ? 55 : (int) clamp(58 + comps.size(), 50, 93);

    result.put("estimate", estimate);
    result.put("low", low);
    result.put("high", high);
    result.put("pricePerM2", Math.round(medianPerM2 * (1 + totalAdjPct / 100.0)));
    result.put("confidence", confidence);
    result.put("vsMarketPct", vsMarketPct);
    result.put("evaluation", evaluation);
    result.put("factors", factors);
    result.put("comparables", comparables);
    result.put("trend", trend);
    return result;
  }

  private static double avgFloorArea(List<Map<String, Object>> comps) {
    double s = 0;
    int n = 0;
    for (Map<String, Object> c : comps) {
      double a = num(c.get("exclusive_area_m2"));
      if (a > 0) {
        s += a;
        n++;
      }
    }
    return n > 0 ? s / n : 1;
  }

  private Map<String, Object> factor(String name, double pct, boolean petFeature) {
    Map<String, Object> f = new LinkedHashMap<>();
    f.put("name", name);
    f.put("pct", pct);
    f.put("petFeature", petFeature);
    return f;
  }

  private String toDbType(String tradeType, String propertyType) {
    boolean trade =
        tradeType == null || tradeType.contains("매매") || "SALE".equalsIgnoreCase(tradeType);
    String pt = propertyType == null ? "" : propertyType;
    String base;
    if (pt.startsWith("OFFICETEL")) {
      base = "OFFI"; // 오피스텔
    } else if (pt.startsWith("HOUSE")) {
      base = "SH"; // 단독·다가구
    } else if (pt.startsWith("VILLA") || pt.startsWith("ROOM") || pt.startsWith("OTHER")) {
      base = "RH"; // 연립다세대(빌라). 원룸·기타는 연립으로 근사
    } else {
      base = "APT"; // 아파트 + 기본값
    }
    return base + (trade ? "_TRADE" : "_RENT");
  }

  private RentMode rentMode(String tradeType) {
    if (tradeType == null) {
      return RentMode.NONE;
    }
    if (tradeType.contains("전세") || "JEONSE".equalsIgnoreCase(tradeType)) {
      return RentMode.JEONSE;
    }
    if (tradeType.contains("월세") || "MONTHLY_RENT".equalsIgnoreCase(tradeType)) {
      return RentMode.WOLSE;
    }
    return RentMode.NONE;
  }

  private String label(String tradeType) {
    if (tradeType == null || tradeType.contains("매매") || "SALE".equalsIgnoreCase(tradeType)) {
      return "예상 매매가";
    }
    if (tradeType.contains("전세") || "JEONSE".equalsIgnoreCase(tradeType)) {
      return "예상 전세가";
    }
    return "예상 보증금";
  }

  private static double num(Object o) {
    if (o == null) {
      return 0;
    }
    if (o instanceof Number n) {
      return n.doubleValue();
    }
    try {
      return Double.parseDouble(String.valueOf(o));
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  private static double percentile(List<Double> sorted, double pct) {
    if (sorted.isEmpty()) {
      return 0;
    }
    double idx = (pct / 100.0) * (sorted.size() - 1);
    int lo = (int) Math.floor(idx);
    int hi = (int) Math.ceil(idx);
    if (lo == hi) {
      return sorted.get(lo);
    }
    return sorted.get(lo) + (sorted.get(hi) - sorted.get(lo)) * (idx - lo);
  }

  private static double clamp(double v, double min, double max) {
    return Math.max(min, Math.min(max, v));
  }

  private static double round1(double v) {
    return Math.round(v * 10.0) / 10.0;
  }
}
