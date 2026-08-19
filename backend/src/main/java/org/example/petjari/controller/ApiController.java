package org.example.petjari.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.repository.DealComplexRepository;
import org.example.petjari.repository.PetAmenityRepository;
import org.example.petjari.repository.RegionRepository;
import org.example.petjari.service.NewsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ApiController {

  private final RegionRepository regionRepository;
  private final DealComplexRepository dealComplexRepository;
  private final NewsService newsService;
  private final PetAmenityRepository petAmenityRepository;
  private final org.example.petjari.service.PricePredictionService pricePredictionService;

  @GetMapping("/regions")
  public Object regions(
      @RequestParam(required = false) String level,
      @RequestParam(required = false) String sidoCode,
      @RequestParam(required = false) String sigunguCode) {
    if ("sigungu".equals(level)) {
      return regionRepository.findSigunguBySido(sidoCode);
    }
    if ("emd".equals(level)) {
      return regionRepository.findEmdBySigungu(sigunguCode);
    }
    return regionRepository.findSidoList();
  }

  @GetMapping("/sigungu-coords")
  public Object sigunguCoords() {
    return regionRepository.findSigunguCoords();
  }

  /** 실거래가 단지 목록(집계) — transaction_deals 를 단지 단위로 묶어 반환(디자인 실거래가 모드). */
  @GetMapping("/deal-complexes")
  public Object dealComplexes(
      @RequestParam(defaultValue = "apt-deal") String dealType,
      @RequestParam(required = false) String gugunCode,
      @RequestParam(required = false) String dongName) {
    return dealComplexRepository.listComplexes(dealType, gugunCode, dongName, 200);
  }

  /** 한 단지의 거래 내역 + 월별 시세 추이(단지 상세). */
  @GetMapping("/deal-complexes/detail")
  public Object dealComplexDetail(
      @RequestParam(defaultValue = "apt-deal") String dealType,
      @RequestParam String aptName,
      @RequestParam String umdName,
      @RequestParam String sigunguCd) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("deals", dealComplexRepository.complexDeals(dealType, aptName, umdName, sigunguCd));
    body.put("trend", dealComplexRepository.monthlyTrend(dealType, aptName, umdName, sigunguCd));
    return body;
  }

  @GetMapping("/news")
  public Object news(@RequestParam(required = false) String q) {
    return newsService.search(q);
  }

  /** 가격 예측 — 실거래가 비교사례 기반 적정가 추정(분석 화면). */
  @GetMapping("/price-prediction")
  public Object pricePrediction(
      @RequestParam String sigunguCode,
      @RequestParam(required = false) String umdName,
      @RequestParam(defaultValue = "매매") String tradeType,
      @RequestParam(defaultValue = "APARTMENT") String propertyType,
      @RequestParam double areaM2,
      @RequestParam(required = false) Integer floor,
      @RequestParam(required = false) Integer buildYear,
      @RequestParam(required = false) List<String> petFeatures) {
    return pricePredictionService.predict(
        sigunguCode, umdName, tradeType, propertyType, areaM2, floor, buildYear, petFeatures);
  }

  @GetMapping("/veterinary-clinics")
  public Object veterinaryClinics(
      @RequestParam(required = false) Double minLat,
      @RequestParam(required = false) Double maxLat,
      @RequestParam(required = false) Double minLng,
      @RequestParam(required = false) Double maxLng,
      @RequestParam(defaultValue = "500") int limit) {
    return petAmenityRepository.findByType("VETERINARY", minLat, maxLat, minLng, maxLng, limit);
  }

  /** 공원·산책 공간 레이어. */
  @GetMapping("/walking-spaces")
  public Object walkingSpaces(
      @RequestParam(required = false) Double minLat,
      @RequestParam(required = false) Double maxLat,
      @RequestParam(required = false) Double minLng,
      @RequestParam(required = false) Double maxLng,
      @RequestParam(defaultValue = "500") int limit) {
    return petAmenityRepository.findByType("WALKING_PARK", minLat, maxLat, minLng, maxLng, limit);
  }

  /** 미용·돌봄·용품 등 반려동물 생활 서비스 레이어. */
  @GetMapping("/pet-services")
  public Object petServices(
      @RequestParam(required = false) Double minLat,
      @RequestParam(required = false) Double maxLat,
      @RequestParam(required = false) Double minLng,
      @RequestParam(required = false) Double maxLng,
      @RequestParam(defaultValue = "500") int limit) {
    return petAmenityRepository.findByType("PET_SERVICE", minLat, maxLat, minLng, maxLng, limit);
  }
}
