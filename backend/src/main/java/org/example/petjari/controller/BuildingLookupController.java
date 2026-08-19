package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.batch.building.BuildingInfo;
import org.example.petjari.batch.building.BuildingRegisterApiClient;
import org.example.petjari.model.UserSession;
import org.example.petjari.web.WebSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 매물 등록 보조 — 주소(법정동코드 + 번지/지번)로 건축물대장(표제부)을 조회해 엘리베이터 등 공식 정보를 자동으로 채운다.
 *
 * <p>조회 실패(키 미설정·외부 API 오류·해당 필지 없음)는 모두 {@code found=false}로 응답해, 프론트가 수동 입력으로 폴백하게 한다. 외부 API 쿼터
 * 보호를 위해 로그인 사용자만 호출할 수 있다.
 */
@RestController
@RequestMapping("/api/buildings")
public class BuildingLookupController {

  private static final Logger log = LoggerFactory.getLogger(BuildingLookupController.class);

  private final BuildingRegisterApiClient apiClient;

  public BuildingLookupController(BuildingRegisterApiClient apiClient) {
    this.apiClient = apiClient;
  }

  /** 주소 기반 건축물대장 조회. legalDongCode=법정동코드(10), bun=번지, ji=지번, platGbCd=0(대지)/1(산). */
  @GetMapping("/lookup")
  public ResponseEntity<?> lookup(
      HttpServletRequest req,
      @RequestParam String legalDongCode,
      @RequestParam String bun,
      @RequestParam(required = false, defaultValue = "0") String ji,
      @RequestParam(required = false, defaultValue = "0") String platGbCd) {
    UserSession user = WebSupport.currentUser(req);
    if (user == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "로그인이 필요합니다."));
    }
    return ResponseEntity.ok(resolve(legalDongCode, bun, ji, platGbCd));
  }

  /** 조회 로직(요청·인증과 분리해 단위 테스트 가능). 실패·미존재는 {@code found=false}. */
  Map<String, Object> resolve(String legalDongCode, String bun, String ji, String platGbCd) {
    String code = legalDongCode == null ? "" : legalDongCode.trim();
    if (code.length() < 10 || bun == null || bun.isBlank()) {
      return Map.of("found", false, "reason", "주소 정보가 부족합니다.");
    }
    try {
      Optional<BuildingInfo> found =
          apiClient.fetchBuilding(
              code.substring(0, 5), code.substring(5, 10), platGbCd, pad4(bun), pad4(ji));
      if (found.isEmpty()) {
        return Map.of("found", false);
      }
      BuildingInfo building = found.get();
      Integer elevatorCount = building.elevatorCount();
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("found", true);
      result.put("elevatorCount", elevatorCount);
      result.put("hasElevator", elevatorCount != null && elevatorCount > 0);
      result.put("buildingName", building.buildingName());
      result.put("groundFloorCount", building.groundFloorCount());
      result.put("undergroundFloorCount", building.undergroundFloorCount());
      result.put("buildingPk", building.mgmBldrgstPk());
      return result;
    } catch (Exception e) {
      log.warn(
          "Building lookup failed: legalDongCode={}, bun={}, ji={}: {}",
          code,
          bun,
          ji,
          e.getMessage());
      return Map.of("found", false, "reason", "건축물대장 조회에 실패했습니다.");
    }
  }

  /** 번지/지번을 건축물대장 API 형식(4자리 0패딩)으로. 숫자만 추출. */
  private static String pad4(String value) {
    String digits = value == null ? "" : value.replaceAll("[^0-9]", "");
    if (digits.isEmpty()) {
      digits = "0";
    }
    return digits.length() >= 4 ? digits : "0".repeat(4 - digits.length()) + digits;
  }
}
