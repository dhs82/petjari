package org.example.petjari.batch.hospital;

import java.util.List;

/** 병원정보 외부 API 접근 추상화. ItemReader는 이 인터페이스에만 의존하므로, 테스트에서 가짜 구현으로 교체해 네트워크 없이 잡 전체를 검증할 수 있다. */
public interface HospitalApiClient {

  /**
   * 한 페이지를 조회한다.
   *
   * @param pageNo 1부터 시작하는 페이지 번호
   * @param numOfRows 페이지당 행 수
   * @param sidoCd 시도코드 필터(없으면 null)
   * @return 조회 결과 페이지
   */
  HospitalApiPage fetchPage(int pageNo, int numOfRows, String sidoCd);

  /** API 한 페이지 응답: 적재 대상 행과 전체 건수. */
  record HospitalApiPage(List<RawHospital> items, int totalCount) {}
}
