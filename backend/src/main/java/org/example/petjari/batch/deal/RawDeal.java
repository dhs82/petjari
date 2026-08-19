package org.example.petjari.batch.deal;

import lombok.Builder;
import lombok.Getter;

/** RTMS 실거래가 응답 1건(item) 발췌. */
@Getter
@Builder
public class RawDeal {
  private String dealType; // APT/RH/OFFI/SH × _TRADE/_RENT
  private String aptName; // aptNm(아파트)/mhouseNm(연립)/offiNm(오피스텔)/houseType(단독·다가구)
  private String sggCd; // 시군구코드
  private String umdCd; // 읍면동코드(전월세·연립 응답엔 없을 수 있음)
  private String umdName; // umdNm 법정동명
  private String jibun; // 지번
  private String exclusiveArea; // excluUseAr 전용면적
  private String floor; // 층
  private String buildYear; // 건축년도
  private String dealAmount; // 매매 거래금액(만원, 콤마)
  private String deposit; // 전월세 보증금(만원, 콤마)
  private String monthlyRent; // 전월세 월세(만원)
  private String dealYear;
  private String dealMonth;
  private String dealDay;
}
