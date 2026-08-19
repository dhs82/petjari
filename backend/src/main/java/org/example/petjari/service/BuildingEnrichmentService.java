package org.example.petjari.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.batch.building.BuildingInfo;
import org.example.petjari.batch.building.BuildingRegisterApiClient;
import org.example.petjari.repository.BuildingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 매물 ↔ 건축물대장 보강. 매물 지역 법정동코드 + 번지로 표제부를 조회해 buildings에 적재하고 매물에 연결한 뒤 점수를 재계산한다.
 *
 * <p>건물이 연결되면 엘리베이터 점수는 매물 수동 입력 대신 건축물대장 승용승강기수(공식)를 따른다({@code
 * PetFitScoreRepository.findPetPolicy}에서 override).
 */
@Service
@RequiredArgsConstructor
public class BuildingEnrichmentService {

  private static final Logger log = LoggerFactory.getLogger(BuildingEnrichmentService.class);

  private final BuildingRegisterApiClient apiClient;
  private final BuildingRepository buildingRepository;
  private final PetFitScoreService petFitScoreService;

  /** 매물의 건축물대장(번지 bun/지번 ji)을 조회·적재·연결하고 점수를 갱신한다. */
  @Transactional
  public Optional<BuildingInfo> enrich(long propertyId, String bun, String ji) {
    Optional<String> legalDongCode = buildingRepository.findLegalDongCode(propertyId);
    if (legalDongCode.isEmpty()) {
      throw new IllegalArgumentException("매물 지역의 법정동코드가 없어 건축물대장을 조회할 수 없습니다.");
    }
    String code = legalDongCode.get();
    String sigunguCd = code.substring(0, 5);
    String bjdongCd = code.substring(5, 10);

    Optional<BuildingInfo> building =
        apiClient.fetchBuilding(sigunguCd, bjdongCd, "0", pad4(bun), pad4(ji));
    if (building.isEmpty() || building.get().mgmBldrgstPk() == null) {
      log.info("No building register match: propertyId={}, {}-{}-{}", propertyId, code, bun, ji);
      return Optional.empty();
    }

    BuildingInfo info = building.get();
    buildingRepository.upsertBuilding(info);
    buildingRepository.linkProperty(propertyId, info.mgmBldrgstPk());
    petFitScoreService.recalculate(propertyId);
    log.info(
        "Building enriched: propertyId={}, pk={}, name={}, elevators={}",
        propertyId,
        info.mgmBldrgstPk(),
        info.buildingName(),
        info.elevatorCount());
    return building;
  }

  /** 번지/지번을 건축물대장 형식(4자리 0패딩)으로 정규화. */
  private static String pad4(String value) {
    String digits = value == null ? "0" : value.replaceAll("[^0-9]", "");
    if (digits.isEmpty()) {
      digits = "0";
    }
    return String.format("%04d", Integer.parseInt(digits));
  }
}
