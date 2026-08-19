package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.ScoredProperty;
import org.example.petjari.model.UserSession;
import org.example.petjari.service.PetFitScoreService;
import org.example.petjari.service.PropertyService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 펫 적합도 점수 + 사용자 가중치 API.
 *
 * <p>점수 조회는 공개(객관 카테고리 점수 + 기본 가중치 종합점수). 개인화 종합점수는 프론트가 사용자 가중치로 실시간 재계산하거나, 저장된 가중치로 이 서버가 계산한다.
 * 가중치 조회/저장은 로그인 필요.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PetFitScoreController {

  private final PetFitScoreService scoreService;
  private final PropertyService propertyService;

  /** 매물 펫 적합도 점수. 로그인 시 본인 가중치를 적용한다. */
  @GetMapping("/properties/{propertyId}/pet-fit-score")
  public ResponseEntity<?> score(HttpServletRequest req, @PathVariable long propertyId) {
    if (propertyService.findById(propertyId).isEmpty()) {
      return error(HttpStatus.NOT_FOUND, "매물을 찾을 수 없습니다.");
    }
    UserSession user = WebSupport.currentUser(req);
    if (user == null || user.getMemberId() == null) {
      return ResponseEntity.ok(scoreService.getScore(propertyId, PetFitWeights.DEFAULT));
    }
    return ResponseEntity.ok(scoreService.getScoreForUser(propertyId, user.getMemberId()));
  }

  /** 펫 적합도 맞춤 검색. */
  @GetMapping("/pet-fit-search")
  public List<ScoredProperty> search(
      @RequestParam(required = false) String sido,
      @RequestParam(required = false) String sigungu,
      @RequestParam(required = false) String sidoCode,
      @RequestParam(required = false) String sigunguCode,
      @RequestParam(required = false) String eupmyeondong,
      @RequestParam(defaultValue = "200") int limit,
      @RequestParam(defaultValue = "all") String include) {
    return scoreService.searchScoredProperties(
        sido, sigungu, sidoCode, sigunguCode, eupmyeondong, limit, include);
  }

  /** 점수 재계산(매물 소유자/관리자). 매물 등록/수정 시 자동 갱신되지만 수동 트리거도 제공. */
  @PostMapping("/properties/{propertyId}/pet-fit-score/recalculate")
  public ResponseEntity<?> recalculate(HttpServletRequest req, @PathVariable long propertyId) {
    UserSession user = WebSupport.currentUser(req);
    if (user == null || user.getMemberId() == null) {
      return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
    }
    if (!isAdmin(user)
        && propertyService.findManagedById(user.getMemberId(), propertyId).isEmpty()) {
      return error(HttpStatus.FORBIDDEN, "매물 소유자 또는 관리자만 점수를 재계산할 수 있습니다.");
    }
    scoreService.recalculate(propertyId);
    return ResponseEntity.ok(Map.of("message", "펫 적합도 점수를 재계산했습니다."));
  }

  /** 전체 매물 점수 일괄 재계산(관리자). 배치로 시설 데이터를 적재한 뒤 한 번 호출해 기존 매물 점수를 갱신한다. */
  @PostMapping("/pet-fit-score/recalculate-all")
  public ResponseEntity<?> recalculateAll(HttpServletRequest req) {
    UserSession user = WebSupport.currentUser(req);
    if (user == null || user.getMemberId() == null) {
      return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
    }
    if (!isAdmin(user)) {
      return error(HttpStatus.FORBIDDEN, "관리자만 전체 점수를 재계산할 수 있습니다.");
    }
    int count = scoreService.recalculateAll();
    return ResponseEntity.ok(Map.of("message", count + "개 매물 점수를 재계산했습니다.", "count", count));
  }

  /** 내 펫 적합도 가중치 조회(없으면 기본값). */
  @GetMapping("/me/pet-fit-weights")
  public ResponseEntity<?> myWeights(HttpServletRequest req) {
    UserSession user = WebSupport.currentUser(req);
    if (user == null || user.getMemberId() == null) {
      return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
    }
    return ResponseEntity.ok(scoreService.getWeights(user.getMemberId()));
  }

  /** 내 펫 적합도 가중치 저장. */
  @PutMapping("/me/pet-fit-weights")
  public ResponseEntity<?> saveWeights(
      HttpServletRequest req, @RequestBody WeightsRequest request) {
    UserSession user = WebSupport.currentUser(req);
    if (user == null || user.getMemberId() == null) {
      return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
    }
    PetFitWeights saved = scoreService.saveWeights(user.getMemberId(), request.toWeights());
    return ResponseEntity.ok(Map.of("message", "가중치를 저장했습니다.", "weights", saved));
  }

  private boolean isAdmin(UserSession user) {
    return "ADMIN".equals(user.getRole());
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("message", message));
  }

  /** 가중치 저장 요청. null은 0으로 처리(해당 카테고리 가중치 제외). */
  public record WeightsRequest(
      Integer access,
      Integer petMobilitySafety,
      Integer veterinary,
      Integer walkingParks,
      Integer dailyConvenience,
      Integer petServices,
      Integer transit) {

    PetFitWeights toWeights() {
      return new PetFitWeights(
          orZero(access),
          orZero(petMobilitySafety),
          orZero(veterinary),
          orZero(walkingParks),
          orZero(dailyConvenience),
          orZero(petServices),
          orZero(transit));
    }

    private static int orZero(Integer value) {
      return value == null ? 0 : value;
    }
  }
}
