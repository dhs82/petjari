package org.example.petjari.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.example.petjari.util.ValidationRules;

/** 역경매 제안 요청 폼. */
public final class OfferForm {

  private OfferForm() {}

  /** 중개사가 보내는 제안. 금액 단위는 원(properties와 동일). */
  public record Request(
      @NotNull(message = "제안할 매물을 선택해주세요.") Long propertyId,
      @NotNull(message = "제안 거래가를 입력해주세요.") @Positive(message = "제안 거래가는 0보다 커야 합니다.")
          Long offerAmount,
      @PositiveOrZero(message = "월세는 0 이상으로 입력해주세요.") Long monthlyRent,
      @DecimalMin(value = "0.0", message = "중개보수율은 0~99.99% 사이로 입력해주세요.")
          @DecimalMax(value = ValidationRules.FEE_RATE_MAX, message = "중개보수율은 0~99.99% 사이로 입력해주세요.")
          Double brokerageFeeRate,
      String petPolicyVisit,
      @Size(max = ValidationRules.OFFER_MESSAGE_MAX, message = "메시지는 1000자 이내로 입력해주세요.")
          String message) {}
}
