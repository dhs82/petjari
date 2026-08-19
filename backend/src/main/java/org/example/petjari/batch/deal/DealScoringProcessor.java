package org.example.petjari.batch.deal;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.FacilityCounts;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.repository.PetFitScoreRepository;
import org.example.petjari.service.AddressGeocodingService;
import org.example.petjari.service.PetFitScoreCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

/**
 * 실거래가 검증 + 점수 매핑 Processor — {@link RawDeal} → {@link TransactionDeal}.
 *
 * <p><b>좌표(지도 핀)</b>는 지번(필지) 단위 정밀 지오코딩: "{시도명} {시군구명} {법정동명} {지번}"을 필지별 1회 지오코딩하고 좌표를 캐시한다(같은 단지의
 * 여러 거래는 같은 필지 좌표 공유). 지번 지오코딩 실패 시에만 법정동 중심점으로 폴백한다 — 이렇게 해야 마커가 행정복지센터(동 중심)가 아니라 실제 건물에 찍힌다.
 *
 * <p><b>펫 생활권 점수</b>는 동(시군구+법정동) 단위 근사다. 동물병원·산책공간·생활편의·펫서비스·교통만 계산하며 매물별 정책은 알 수 없으므로 비운다.
 */
@Component
public class DealScoringProcessor implements ItemProcessor<RawDeal, TransactionDeal> {

  private static final Logger log = LoggerFactory.getLogger(DealScoringProcessor.class);
  private static final PropertyForm.PetPolicyInput EMPTY =
      new PropertyForm.PetPolicyInput(
          null, null, null, null, null, null, null, null, null, null, null, null);

  private final AddressGeocodingService geocodingService;
  private final PetFitScoreRepository scoreRepository;
  private final PetFitScoreCalculator calculator;
  private final SigunguNameResolver sigunguNameResolver;

  // 시군구|법정동 → 동 점수(동 중심 좌표·주변시설 점수). 동 단위 1회만 지오코딩·집계.
  private final Map<String, DongScore> cache = new ConcurrentHashMap<>();
  // 시군구|법정동|지번 → 필지 좌표(지도 핀). 필지 단위 1회만 지오코딩.
  private final Map<String, Coord> coordCache = new ConcurrentHashMap<>();

  public DealScoringProcessor(
      AddressGeocodingService geocodingService,
      PetFitScoreRepository scoreRepository,
      PetFitScoreCalculator calculator,
      SigunguNameResolver sigunguNameResolver) {
    this.geocodingService = geocodingService;
    this.scoreRepository = scoreRepository;
    this.calculator = calculator;
    this.sigunguNameResolver = sigunguNameResolver;
  }

  private record DongScore(
      BigDecimal lat, BigDecimal lng, CategoryScores scores, double total, String grade) {}

  private record Coord(BigDecimal lat, BigDecimal lng) {}

  @Override
  public TransactionDeal process(RawDeal raw) {
    if (raw.getAptName() == null || raw.getSggCd() == null) {
      return null;
    }
    boolean rent = isRent(raw.getDealType());
    DongScore dong = resolveDong(raw);
    Coord pin = resolveCoord(raw, dong); // 핀: 지번 정밀, 실패 시 동 중심 폴백
    return TransactionDeal.builder()
        .dealType(raw.getDealType())
        .aptName(raw.getAptName())
        .sigunguCd(raw.getSggCd())
        .umdCd(raw.getUmdCd())
        .umdName(raw.getUmdName())
        .jibun(raw.getJibun())
        .exclusiveAreaM2(decimal(raw.getExclusiveArea()))
        .floor(integer(raw.getFloor()))
        .buildYear(integer(raw.getBuildYear()))
        // 전월세는 deal_amount에 보증금을, monthly_rent에 월세를 담는다.
        .dealAmount(won(rent ? raw.getDeposit() : raw.getDealAmount()))
        .monthlyRent(rent ? won(raw.getMonthlyRent()) : null)
        .dealDate(dealDate(raw))
        .latitude(pin.lat())
        .longitude(pin.lng())
        .scores(dong.scores())
        .totalScore(dong.total())
        .grade(dong.grade())
        .sourceHash(sourceHash(raw))
        .build();
  }

  /** 필지(시군구+법정동+지번) 단위로 실제 건물 좌표를 1회 지오코딩해 캐시. 실패 시 동 중심 좌표로 폴백. */
  private Coord resolveCoord(RawDeal raw, DongScore dong) {
    String jibun = raw.getJibun() == null ? "" : raw.getJibun().trim();
    if (jibun.isEmpty()) {
      return new Coord(dong.lat(), dong.lng());
    }
    String key = nullSafe(raw.getSggCd()) + "|" + nullSafe(raw.getUmdName()) + "|" + jibun;
    return coordCache.computeIfAbsent(key, k -> computeCoord(raw, jibun, dong));
  }

  private Coord computeCoord(RawDeal raw, String jibun, DongScore dong) {
    String full = sigunguNameResolver.fullNameOf(raw.getSggCd());
    String address = ((full == null ? "" : full + " ") + nullSafe(raw.getUmdName()) + " " + jibun);
    Optional<AddressGeocodingService.Coordinates> coords =
        geocodingService.findCoordinates(address.trim());
    if (coords.isEmpty()) {
      log.warn("실거래가 지번 좌표 변환 실패(동 중심 폴백): {}", address);
      return new Coord(dong.lat(), dong.lng());
    }
    return new Coord(
        BigDecimal.valueOf(coords.get().latitude()), BigDecimal.valueOf(coords.get().longitude()));
  }

  private static boolean isRent(String dealType) {
    return dealType != null && dealType.endsWith("RENT");
  }

  /** 위치(시군구+법정동명) 단위로 좌표·주변시설 점수를 1회 계산해 캐시. 거래 종류와 무관하게 공유. */
  private DongScore resolveDong(RawDeal raw) {
    String locationKey = nullSafe(raw.getSggCd()) + "|" + nullSafe(raw.getUmdName());
    return cache.computeIfAbsent(locationKey, key -> computeDong(raw));
  }

  private DongScore computeDong(RawDeal raw) {
    String sigunguName = sigunguNameResolver.fullNameOf(raw.getSggCd());
    String address = (sigunguName == null ? "" : sigunguName + " ") + nullSafe(raw.getUmdName());
    Optional<AddressGeocodingService.Coordinates> coords =
        address.isBlank() ? Optional.empty() : geocodingService.findCoordinates(address.trim());
    if (coords.isEmpty()) {
      log.warn("실거래가 동 좌표 변환 실패: {}", address);
      CategoryScores zero = calculator.categoryScores(EMPTY, new FacilityCounts(0, 0, 0, 0, 0));
      return new DongScore(null, null, zero, 0.0, calculator.grade(0.0));
    }
    double lat = coords.get().latitude();
    double lng = coords.get().longitude();
    FacilityCounts counts =
        scoreRepository.countNearby(lat, lng, PetFitScoreCalculator.NEARBY_RADIUS_KM);
    CategoryScores scores = calculator.categoryScores(EMPTY, counts);
    double total = calculator.weightedTotal(scores, PetFitWeights.DEFAULT);
    return new DongScore(
        BigDecimal.valueOf(lat), BigDecimal.valueOf(lng), scores, total, calculator.grade(total));
  }

  private static LocalDate dealDate(RawDeal raw) {
    Integer y = integer(raw.getDealYear());
    Integer m = integer(raw.getDealMonth());
    Integer d = integer(raw.getDealDay());
    if (y == null || m == null || d == null) {
      return null;
    }
    try {
      return LocalDate.of(y, m, d);
    } catch (RuntimeException e) {
      return null;
    }
  }

  private static Long won(String dealAmount) {
    Integer man = integer(dealAmount);
    return man == null ? null : man * 10_000L;
  }

  private static Integer integer(String value) {
    if (value == null) {
      return null;
    }
    String digits = value.replaceAll("[^0-9-]", "");
    if (digits.isEmpty() || "-".equals(digits)) {
      return null;
    }
    try {
      return Integer.valueOf(digits);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static BigDecimal decimal(String value) {
    if (value == null) {
      return null;
    }
    try {
      return new BigDecimal(value.replaceAll("[^0-9.]", ""));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static String sourceHash(RawDeal raw) {
    String raw0 =
        String.join(
            "|",
            nullSafe(raw.getDealType()),
            nullSafe(raw.getSggCd()),
            nullSafe(raw.getUmdName()),
            nullSafe(raw.getJibun()),
            nullSafe(raw.getAptName()),
            nullSafe(raw.getExclusiveArea()),
            nullSafe(raw.getFloor()),
            nullSafe(raw.getDealYear()),
            nullSafe(raw.getDealMonth()),
            nullSafe(raw.getDealDay()),
            nullSafe(raw.getDealAmount()),
            nullSafe(raw.getDeposit()),
            nullSafe(raw.getMonthlyRent()));
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(raw0.getBytes(StandardCharsets.UTF_8));
      StringBuilder hex = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
      }
      return hex.toString();
    } catch (Exception e) {
      return raw0;
    }
  }

  private static String nullSafe(String v) {
    return v == null ? "" : v;
  }
}
