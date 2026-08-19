package org.example.petjari.batch.deal;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Builder;
import lombok.Getter;
import org.example.petjari.model.CategoryScores;

/** transaction_deals 한 행에 대응하는 도메인 아이템(좌표·주변시설 점수 포함). */
@Getter
@Builder
public class TransactionDeal {
  private String dealType;
  private String aptName;
  private String sigunguCd;
  private String umdCd;
  private String umdName;
  private String jibun;
  private BigDecimal exclusiveAreaM2;
  private Integer floor;
  private Integer buildYear;
  private Long dealAmount; // 원 (매매가 또는 전월세 보증금)
  private Long monthlyRent; // 원 (전월세 월세, 매매는 null)
  private LocalDate dealDate;
  private BigDecimal latitude; // 법정동 중심 근사
  private BigDecimal longitude;
  private CategoryScores scores; // 주변시설 점수(건물 항목은 null)
  private double totalScore; // 기본 가중치 주변시설 종합
  private String grade;
  private String sourceHash; // 멱등 키
}
