package org.example.petjari.batch.facility;

import java.util.List;

/** 장애인편의시설 API 추상화(테스트에서 가짜 구현 주입). */
public interface DisabledFacilityApiClient {

  FacilityApiPage fetchPage(int pageNo, int numOfRows);

  /** 한 페이지 응답(아이템 + 전체 건수). */
  record FacilityApiPage(List<RawDisabledFacility> items, int totalCount) {}
}
