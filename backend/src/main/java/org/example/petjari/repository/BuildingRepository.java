package org.example.petjari.repository;

import java.util.Optional;
import org.example.petjari.batch.building.BuildingInfo;
import org.example.petjari.mapper.BuildingMapper;
import org.springframework.stereotype.Repository;

/** 건축물대장 도메인(buildings) 저장 + 매물 연결. petjari DataSource 사용. */
@Repository
public class BuildingRepository {

  private final BuildingMapper buildingMapper;

  public BuildingRepository(BuildingMapper buildingMapper) {
    this.buildingMapper = buildingMapper;
  }

  /** 매물 지역의 법정동코드(10자리). sigunguCd=앞5, bjdongCd=뒤5. 없으면 empty. */
  public Optional<String> findLegalDongCode(long propertyId) {
    return Optional.ofNullable(buildingMapper.findLegalDongCode(propertyId))
        .filter(code -> code.length() >= 10);
  }

  /** 건축물대장 표제부 1건 UPSERT(자연키 mgm_bldrgst_pk). */
  public void upsertBuilding(BuildingInfo b) {
    buildingMapper.upsertBuilding(b);
  }

  /** 매물에 건축물대장 PK 연결. */
  public int linkProperty(long propertyId, String mgmBldrgstPk) {
    return buildingMapper.linkProperty(propertyId, mgmBldrgstPk);
  }
}
