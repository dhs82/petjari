package org.example.petjari.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.OfferForm;
import org.example.petjari.repository.PropertyOfferRepository;
import org.example.petjari.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 역경매 제안 비즈니스 로직. 권한(중개사/집주인)은 컨트롤러에서 1차 거르고, 소유·상태 검증은 여기서 한다. */
@Service
@RequiredArgsConstructor
public class OfferService {

  private static final Set<String> VISITS = Set.of("POSSIBLE", "NEGOTIABLE", "IMPOSSIBLE");

  private final PropertyOfferRepository offerRepository;
  private final UserRepository userRepository;
  private final NotificationService notificationService;

  // ---- 중개사 ----

  @Transactional(readOnly = true)
  public List<Map<String, Object>> availableForAgent(long agentUserId) {
    return offerRepository.availableForAgent(agentUserId, 200);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> sentByAgent(long agentUserId) {
    return offerRepository.sentByAgent(agentUserId);
  }

  @Transactional
  public void submitOffer(long agentUserId, boolean isAdmin, OfferForm.Request req) {
    // 필드 단위 검증(필수·범위·길이)은 OfferForm.Request의 Bean Validation(@Valid)에서 처리한다.
    // 여기서는 매물 상태(제안 수신 가능 여부) 같은 도메인 규칙만 본다.
    if (req == null || req.propertyId() == null) {
      throw new IllegalArgumentException("제안할 매물을 선택해주세요.");
    }
    // 탈퇴와 같은 user → property 잠금 순서를 사용해 탈퇴 커밋 뒤 늦은 PENDING 제안이 생기지 않게 한다.
    userRepository
        .findActiveEmailByMemberIdForUpdate(agentUserId)
        .orElseThrow(() -> new IllegalArgumentException("현재 제안을 요청할 수 없는 계정입니다."));
    long ownerUserId =
        offerRepository
            .lockOfferablePropertyOwner(req.propertyId())
            .orElseThrow(() -> new IllegalArgumentException("현재 제안을 받지 않는 매물입니다."));
    // 본인이 등록한 매물에는 제안할 수 없다. 단, 시연(한 계정으로 등록→제안)을 위해 관리자는 예외로 허용한다.
    if (!isAdmin && ownerUserId == agentUserId) {
      throw new IllegalArgumentException("본인이 등록한 매물에는 제안할 수 없습니다.");
    }
    String visit = VISITS.contains(req.petPolicyVisit()) ? req.petPolicyVisit() : "NEGOTIABLE";
    if (!offerRepository.upsertPending(
        agentUserId,
        req.propertyId(),
        req.offerAmount(),
        req.monthlyRent(),
        req.brokerageFeeRate(),
        visit,
        req.message())) {
      throw new IllegalArgumentException("이미 종료된 제안은 다시 제출할 수 없습니다.");
    }

    // 매물 주인에게 새 제안 도착 알림.
    if (ownerUserId != agentUserId) {
      notificationService.notify(
          ownerUserId,
          "OFFER_RECEIVED",
          "새 가격 제안",
          "내 매물에 새 제안이 도착했어요. ‘받은 제안’에서 확인하세요.",
          "/offers/received");
    }
  }

  // ---- 집주인 ----

  @Transactional(readOnly = true)
  public List<Map<String, Object>> ownerProperties(long ownerUserId) {
    return offerRepository.ownerProperties(ownerUserId);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> offersForOwnerProperty(long ownerUserId, long propertyId) {
    if (!offerRepository.ownsProperty(propertyId, ownerUserId)) {
      throw new IllegalArgumentException("내 매물이 아닙니다.");
    }
    return offerRepository.offersForProperty(propertyId);
  }

  @Transactional
  public void selectOffer(long ownerUserId, long offerId) {
    if (!offerRepository.selectOffer(ownerUserId, offerId)) {
      throw new IllegalArgumentException("선택 가능한 대기 중 제안을 찾을 수 없습니다.");
    }
  }

  @Transactional
  public void rejectOffer(long ownerUserId, long offerId) {
    if (!offerRepository.rejectOffer(ownerUserId, offerId)) {
      throw new IllegalArgumentException("거절 가능한 대기 중 제안을 찾을 수 없습니다.");
    }
  }
}
