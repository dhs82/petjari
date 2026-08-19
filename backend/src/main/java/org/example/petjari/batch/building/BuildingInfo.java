package org.example.petjari.batch.building;

import java.math.BigDecimal;

/**
 * 건축물대장 표제부 1건의 발췌(도메인 buildings 매핑용).
 *
 * @param elevatorCount 승용승강기수(rideUseElvtCnt) — 엘리베이터 유무 판단의 공식 근거
 */
public record BuildingInfo(
    String mgmBldrgstPk,
    String sigunguCd,
    String bjdongCd,
    String bun,
    String ji,
    String address,
    String roadAddress,
    String buildingName,
    String mainPurposeName,
    BigDecimal totalAreaM2,
    Integer groundFloorCount,
    Integer undergroundFloorCount,
    Integer elevatorCount,
    String useApprovalDay) {}
