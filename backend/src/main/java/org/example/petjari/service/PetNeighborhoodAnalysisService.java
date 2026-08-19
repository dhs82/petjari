package org.example.petjari.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.NearbyFacilityChat;
import org.example.petjari.repository.PetNeighborhoodAnalysisRepository;
import org.example.petjari.repository.PetNeighborhoodAnalysisRepository.DistrictMetrics;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** 저장된 전용 펫 생활시설을 근거로 동별 생활권을 비교한다. */
@Service
@RequiredArgsConstructor
public class PetNeighborhoodAnalysisService {

  private final PetNeighborhoodAnalysisRepository repository;

  public Optional<NearbyFacilityChat.PetNeighborhoodAnalysis> analyze(
      NearbyFacilityChat.Request request) {
    if (request == null
        || !StringUtils.hasText(request.sido())
        || !StringUtils.hasText(request.sigungu())) {
      return Optional.empty();
    }
    String sido = request.sido().trim();
    String sigungu = request.sigungu().trim();
    String petType = StringUtils.hasText(request.petType()) ? request.petType().trim() : null;
    List<NearbyFacilityChat.PetNeighborhoodDistrict> districts =
        repository.findDistrictMetrics(sido, sigungu).stream()
            .map(this::toDistrict)
            .sorted(
                Comparator.comparingDouble(NearbyFacilityChat.PetNeighborhoodDistrict::petLifeScore)
                    .reversed()
                    .thenComparing(NearbyFacilityChat.PetNeighborhoodDistrict::dongName))
            .limit(10)
            .toList();
    return Optional.of(
        new NearbyFacilityChat.PetNeighborhoodAnalysis(
            sido,
            sigungu,
            petType,
            "전용 시설 유형(VETERINARY/WALKING_PARK/PET_SERVICE)과 생활편의·교통의 등록 좌표를 반경이 아닌 행정동 주소로 집계한 참고"
                + " 지표입니다. 실제 영업·반려동물 허용 여부는 방문 전 확인해야 합니다.",
            districts));
  }

  public String toPromptContext(NearbyFacilityChat.PetNeighborhoodAnalysis analysis) {
    StringBuilder context = new StringBuilder("PETJARI neighborhood evidence\n");
    context.append("region=").append(analysis.sido()).append(' ').append(analysis.sigungu());
    if (analysis.petType() != null) {
      context.append(" / petType=").append(analysis.petType());
    }
    context.append('\n').append("dataNote=").append(analysis.dataNote()).append('\n');
    for (NearbyFacilityChat.PetNeighborhoodDistrict district : analysis.districts()) {
      context
          .append("- ")
          .append(district.dongName())
          .append(": score=")
          .append(district.petLifeScore())
          .append(" / veterinary=")
          .append(district.veterinaryCount())
          .append(" / walkingParks=")
          .append(district.walkingParkCount())
          .append(" / petServices=")
          .append(district.petServiceCount())
          .append(" / convenience=")
          .append(district.dailyConvenienceCount())
          .append(" / transit=")
          .append(district.transitCount())
          .append('\n');
    }
    return context.toString();
  }

  private NearbyFacilityChat.PetNeighborhoodDistrict toDistrict(DistrictMetrics metrics) {
    double score =
        Math.min(30, metrics.veterinaryCount() * 10.0)
            + Math.min(25, metrics.walkingParkCount() * 12.5)
            + Math.min(20, metrics.petServiceCount() * (20.0 / 3.0))
            + Math.min(10, metrics.dailyConvenienceCount() * 2.0)
            + Math.min(15, metrics.transitCount() * 7.5);
    List<String> reasons = new ArrayList<>();
    List<String> cautions = new ArrayList<>();
    if (metrics.veterinaryCount() > 0) {
      reasons.add("등록된 동물병원 " + metrics.veterinaryCount() + "곳");
    } else {
      cautions.add("등록된 동물병원 정보 없음");
    }
    if (metrics.walkingParkCount() > 0) {
      reasons.add("등록된 산책·공원 공간 " + metrics.walkingParkCount() + "곳");
    } else {
      cautions.add("산책 공간 데이터 확인 필요");
    }
    if (metrics.petServiceCount() > 0) {
      reasons.add("등록된 펫서비스 " + metrics.petServiceCount() + "곳");
    }
    if (reasons.isEmpty()) {
      cautions.add("전용 펫 생활시설 데이터가 부족해 현장 확인 필요");
    }
    return new NearbyFacilityChat.PetNeighborhoodDistrict(
        metrics.dongName(),
        round(score),
        metrics.veterinaryCount(),
        metrics.walkingParkCount(),
        metrics.petServiceCount(),
        metrics.dailyConvenienceCount(),
        metrics.transitCount(),
        reasons,
        cautions);
  }

  private double round(double value) {
    return Math.round(value * 10.0) / 10.0;
  }
}
