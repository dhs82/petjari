package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.example.petjari.model.OfferForm;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 역경매 제안 전체 흐름(등록→제안 가능 노출→제안→받은제안→선택/거절) 통합 검증. */
@SpringBootTest
class OfferServiceTest {

  @Autowired private OfferService offerService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private NotificationService notificationService;
  @Autowired private PlatformTransactionManager transactionManager;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("집주인이 BY_OWNER로 올린 매물은 중개사 '제안 가능한 매물'에 뜬다")
  void byOwnerPropertyAppearsInAvailable() {
    User owner = createUser("offer-owner@example.com", "USER");
    User agent = createUser("offer-agent@example.com", "AGENT");

    long propertyId =
        propertyService.create(
            owner.getMemberId(), ownerRequest("제안받는 집"), "BY_OWNER", "중개보수 할인,빠른 거래");

    List<Map<String, Object>> available = offerService.availableForAgent(agent.getMemberId());
    assertThat(idsOf(available)).contains(propertyId);
    // 다른 사람 매물이므로 내 매물 아님
    assertThat(isMine(cardFor(available, propertyId))).isFalse();
  }

  @Test
  @DisplayName("BY_AGENT(중개사 등록) 매물은 제안 대상이 아니다")
  void byAgentPropertyNotAvailable() {
    User agent = createUser("offer-agent2@example.com", "AGENT");

    long propertyId =
        propertyService.create(agent.getMemberId(), ownerRequest("중개사 매물"), "BY_AGENT", null);

    assertThat(idsOf(offerService.availableForAgent(agent.getMemberId())))
        .doesNotContain(propertyId);
  }

  @Test
  @DisplayName("시연 시나리오: 관리자 한 계정으로 등록→제안 가능 노출→제안→받은제안→선택 전체 루프")
  void adminSingleAccountDemoLoop() {
    User admin = createUser("offer-admin@example.com", "ADMIN");

    long propertyId =
        propertyService.create(
            admin.getMemberId(), ownerRequest("시연용 집주인 매물"), "BY_OWNER", "중개보수 할인");

    // 등록한 본인(관리자=중개사 권한)도 '제안 가능한 매물'에서 본다 — 본인 매물 제외 조건 없음.
    List<Map<String, Object>> myAvailable = offerService.availableForAgent(admin.getMemberId());
    assertThat(idsOf(myAvailable)).contains(propertyId);
    // 시연: 본인이 올린 매물이므로 '내 매물'로 표시된다.
    assertThat(isMine(cardFor(myAvailable, propertyId))).isTrue();

    // 제안 제출 — 본인 매물이지만 관리자는 시연을 위해 예외로 허용된다(isAdmin=true).
    offerService.submitOffer(
        admin.getMemberId(),
        true,
        new OfferForm.Request(propertyId, 26000L, null, 0.3, "POSSIBLE", "빠르게 진행하겠습니다"));

    // 받은 제안: 내 매물 목록에 잡히고
    assertThat(idsOf(offerService.ownerProperties(admin.getMemberId()))).contains(propertyId);

    // 그 매물의 제안 1건(PENDING)
    List<Map<String, Object>> offers =
        offerService.offersForOwnerProperty(admin.getMemberId(), propertyId);
    assertThat(offers).hasSize(1);
    long offerId = ((Number) offers.get(0).get("id")).longValue();
    assertThat(offers.get(0).get("status")).isEqualTo("PENDING");

    // 선택 → SELECTED, 매물은 제안 마감(accepting_offers=FALSE)
    offerService.selectOffer(admin.getMemberId(), offerId);
    assertThat(
            offerService
                .offersForOwnerProperty(admin.getMemberId(), propertyId)
                .get(0)
                .get("status"))
        .isEqualTo("SELECTED");
    assertThat(idsOf(offerService.availableForAgent(admin.getMemberId())))
        .doesNotContain(propertyId);
  }

  @Test
  @DisplayName("중개사당 매물 1건 — 같은 매물에 다시 제안하면 갱신(upsert)된다")
  void resubmitUpdatesExistingOffer() {
    User owner = createUser("offer-owner3@example.com", "USER");
    User agent = createUser("offer-agent3@example.com", "AGENT");
    long propertyId =
        propertyService.create(owner.getMemberId(), ownerRequest("재제안 매물"), "BY_OWNER", null);

    offerService.submitOffer(
        agent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 25000L, null, 0.4, "POSSIBLE", "first"));
    offerService.submitOffer(
        agent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 27000L, null, 0.2, "NEGOTIABLE", "second"));

    List<Map<String, Object>> offers =
        offerService.offersForOwnerProperty(owner.getMemberId(), propertyId);
    assertThat(offers).hasSize(1);
    assertThat(((Number) offers.get(0).get("offer_amount")).longValue()).isEqualTo(27000L);
  }

  @Test
  @DisplayName("제안을 받지 않는 매물(BY_AGENT)에는 제안할 수 없다")
  void cannotOfferOnNonOfferable() {
    User agent = createUser("offer-agent4@example.com", "AGENT");
    long propertyId =
        propertyService.create(agent.getMemberId(), ownerRequest("중개사 매물2"), "BY_AGENT", null);

    assertThatThrownBy(
            () ->
                offerService.submitOffer(
                    agent.getMemberId(),
                    false,
                    new OfferForm.Request(propertyId, 25000L, null, 0.3, "POSSIBLE", null)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("관리자가 아닌 사용자는 본인이 등록한 매물에 제안할 수 없다")
  void cannotOfferOnOwnPropertyWhenNotAdmin() {
    User agent = createUser("offer-self@example.com", "AGENT");
    long propertyId =
        propertyService.create(agent.getMemberId(), ownerRequest("내가 올린 매물"), "BY_OWNER", null);

    assertThatThrownBy(
            () ->
                offerService.submitOffer(
                    agent.getMemberId(),
                    false,
                    new OfferForm.Request(propertyId, 25000L, null, 0.3, "POSSIBLE", null)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("본인이 등록한 매물");
  }

  @Test
  @DisplayName("거절한 제안은 REJECTED로 유지되며 다시 선택할 수 없다")
  void rejectedOfferCannotBeSelected() {
    User owner = createUser("offer-owner5@example.com", "USER");
    User agent = createUser("offer-agent5@example.com", "AGENT");
    long propertyId =
        propertyService.create(owner.getMemberId(), ownerRequest("거절 테스트 매물"), "BY_OWNER", null);
    offerService.submitOffer(
        agent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 25000L, null, 0.3, "POSSIBLE", null));
    long offerId =
        ((Number)
                offerService
                    .offersForOwnerProperty(owner.getMemberId(), propertyId)
                    .get(0)
                    .get("id"))
            .longValue();

    offerService.rejectOffer(owner.getMemberId(), offerId);

    // 거절 후에도 매물은 여전히 제안 받는 중(accepting_offers=TRUE) — 다른 제안 가능
    assertThat(idsOf(offerService.availableForAgent(agent.getMemberId()))).contains(propertyId);
    assertThat(statusOf(owner.getMemberId(), propertyId, offerId)).isEqualTo("REJECTED");

    assertThatThrownBy(() -> offerService.selectOffer(owner.getMemberId(), offerId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("대기 중 제안");
    assertThat(statusOf(owner.getMemberId(), propertyId, offerId)).isEqualTo("REJECTED");

    assertThatThrownBy(
            () ->
                offerService.submitOffer(
                    agent.getMemberId(),
                    false,
                    new OfferForm.Request(propertyId, 26000L, null, 0.2, "NEGOTIABLE", "거절 후 재제출")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("종료된 제안");
    assertThat(statusOf(owner.getMemberId(), propertyId, offerId)).isEqualTo("REJECTED");
  }

  @Test
  @DisplayName("선택한 제안은 SELECTED로 유지되며 다시 거절할 수 없다")
  void selectedOfferCannotBeRejected() {
    User owner = createUser("offer-owner-selected-reject@example.com", "USER");
    User agent = createUser("offer-agent-selected-reject@example.com", "AGENT");
    long propertyId =
        propertyService.create(
            owner.getMemberId(), ownerRequest("선택 후 거절 방지 매물"), "BY_OWNER", null);
    offerService.submitOffer(
        agent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 25500L, null, 0.3, "POSSIBLE", null));
    long offerId = onlyOfferId(owner.getMemberId(), propertyId);

    offerService.selectOffer(owner.getMemberId(), offerId);

    assertThatThrownBy(() -> offerService.rejectOffer(owner.getMemberId(), offerId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("대기 중 제안");
    assertThat(statusOf(owner.getMemberId(), propertyId, offerId)).isEqualTo("SELECTED");
  }

  @Test
  @DisplayName("한 제안을 선택하면 같은 매물의 두 번째 제안은 선택할 수 없다")
  void secondOfferCannotBeSelected() {
    User owner = createUser("offer-owner-second-select@example.com", "USER");
    User firstAgent = createUser("offer-agent-first-select@example.com", "AGENT");
    User secondAgent = createUser("offer-agent-second-select@example.com", "AGENT");
    long propertyId =
        propertyService.create(owner.getMemberId(), ownerRequest("중복 선택 방지 매물"), "BY_OWNER", null);
    offerService.submitOffer(
        firstAgent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 25000L, null, 0.3, "POSSIBLE", null));
    offerService.submitOffer(
        secondAgent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 26000L, null, 0.2, "NEGOTIABLE", null));
    List<Map<String, Object>> offers =
        offerService.offersForOwnerProperty(owner.getMemberId(), propertyId);
    long firstOfferId = ((Number) offers.get(0).get("id")).longValue();
    long secondOfferId = ((Number) offers.get(1).get("id")).longValue();

    offerService.selectOffer(owner.getMemberId(), firstOfferId);

    assertThatThrownBy(() -> offerService.selectOffer(owner.getMemberId(), secondOfferId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("대기 중 제안");
    List<Map<String, Object>> decidedOffers =
        offerService.offersForOwnerProperty(owner.getMemberId(), propertyId);
    assertThat(decidedOffers)
        .extracting(row -> row.get("status"))
        .containsExactlyInAnyOrder("SELECTED", "REJECTED");
  }

  @Test
  @DisplayName("매물이 더 이상 제안을 받지 않으면 PENDING 제안도 선택할 수 없다")
  void pendingOfferCannotBeSelectedWhenPropertyIsNotAccepting() {
    User owner = createUser("offer-owner-closed-property@example.com", "USER");
    User agent = createUser("offer-agent-closed-property@example.com", "AGENT");
    long propertyId =
        propertyService.create(
            owner.getMemberId(), ownerRequest("제안 마감 선택 방지 매물"), "BY_OWNER", null);
    offerService.submitOffer(
        agent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 25000L, null, 0.3, "POSSIBLE", null));
    long offerId = onlyOfferId(owner.getMemberId(), propertyId);
    assertThat(
            jdbcTemplate.update(
                "UPDATE properties SET accepting_offers = FALSE WHERE id = ?", propertyId))
        .isEqualTo(1);

    assertThatThrownBy(() -> offerService.selectOffer(owner.getMemberId(), offerId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("대기 중 제안");
    assertThat(statusOf(owner.getMemberId(), propertyId, offerId)).isEqualTo("PENDING");
  }

  @Test
  @DisplayName("제안이 선택되어 마감된 뒤에는 다른 중개사의 늦은 제안을 저장하지 않는다")
  void cannotSubmitAfterOfferSelection() {
    User owner = createUser("offer-owner-late-submit@example.com", "USER");
    User selectedAgent = createUser("offer-agent-selected@example.com", "AGENT");
    User lateAgent = createUser("offer-agent-late@example.com", "AGENT");
    long propertyId =
        propertyService.create(
            owner.getMemberId(), ownerRequest("선택 후 늦은 제안 방지 매물"), "BY_OWNER", null);
    offerService.submitOffer(
        selectedAgent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 25000L, null, 0.3, "POSSIBLE", null));
    offerService.selectOffer(owner.getMemberId(), onlyOfferId(owner.getMemberId(), propertyId));
    long notificationsBefore = notificationService.recent(owner.getMemberId()).size();

    assertThatThrownBy(
            () ->
                offerService.submitOffer(
                    lateAgent.getMemberId(),
                    false,
                    new OfferForm.Request(propertyId, 26000L, null, 0.2, "NEGOTIABLE", "늦은 제안")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("제안을 받지 않는");

    assertThat(offerService.offersForOwnerProperty(owner.getMemberId(), propertyId))
        .extracting(row -> row.get("status"))
        .containsExactly("SELECTED");
    assertThat(notificationService.recent(owner.getMemberId())).hasSize((int) notificationsBefore);
  }

  @Test
  @DisplayName("매물 마감 트랜잭션과 제안 제출이 경합해도 마감 뒤 PENDING 제안이 생기지 않는다")
  void closingRaceCannotInsertLatePendingOffer() throws Exception {
    User owner = createUser("offer-owner-race@example.com", "USER");
    User lateAgent = createUser("offer-agent-race@example.com", "AGENT");
    long propertyId =
        propertyService.create(
            owner.getMemberId(), ownerRequest("마감 경합 제안 방지 매물"), "BY_OWNER", null);
    CountDownLatch propertyLocked = new CountDownLatch(1);
    CountDownLatch allowCloseCommit = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(2);

    try {
      Future<?> closeFuture =
          executor.submit(
              () ->
                  new TransactionTemplate(transactionManager)
                      .executeWithoutResult(
                          ignored -> {
                            int updated =
                                jdbcTemplate.update(
                                    "UPDATE properties SET accepting_offers = FALSE"
                                        + " WHERE id = ? AND accepting_offers = TRUE",
                                    propertyId);
                            if (updated != 1) {
                              throw new AssertionError("매물 마감 행을 잠그지 못했습니다.");
                            }
                            propertyLocked.countDown();
                            await(allowCloseCommit);
                          }));
      assertThat(propertyLocked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Throwable> submitFuture =
          executor.submit(
              () -> {
                try {
                  offerService.submitOffer(
                      lateAgent.getMemberId(),
                      false,
                      new OfferForm.Request(propertyId, 27000L, null, 0.2, "NEGOTIABLE", "경합 제안"));
                  return null;
                } catch (Throwable throwable) {
                  return throwable;
                }
              });
      assertThatThrownBy(() -> submitFuture.get(200, TimeUnit.MILLISECONDS))
          .isInstanceOf(TimeoutException.class);

      allowCloseCommit.countDown();
      closeFuture.get(5, TimeUnit.SECONDS);
      assertThat(submitFuture.get(5, TimeUnit.SECONDS))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("제안을 받지 않는");
      assertThat(
              jdbcTemplate.queryForObject(
                  "SELECT COUNT(*) FROM property_offers"
                      + " WHERE property_id = ? AND agent_user_id = ?",
                  Long.class,
                  propertyId,
                  lateAgent.getMemberId()))
          .isZero();
      assertThat(notificationService.recent(owner.getMemberId())).isEmpty();
    } finally {
      allowCloseCommit.countDown();
      executor.shutdownNow();
    }
  }

  // --- 헬퍼 ---

  private long onlyOfferId(long ownerUserId, long propertyId) {
    List<Map<String, Object>> offers = offerService.offersForOwnerProperty(ownerUserId, propertyId);
    assertThat(offers).hasSize(1);
    return ((Number) offers.get(0).get("id")).longValue();
  }

  private String statusOf(long ownerUserId, long propertyId, long offerId) {
    return offerService.offersForOwnerProperty(ownerUserId, propertyId).stream()
        .filter(row -> ((Number) row.get("id")).longValue() == offerId)
        .map(row -> (String) row.get("status"))
        .findFirst()
        .orElseThrow();
  }

  private long[] idsOf(List<Map<String, Object>> rows) {
    return rows.stream().mapToLong(m -> ((Number) m.get("id")).longValue()).toArray();
  }

  private Map<String, Object> cardFor(List<Map<String, Object>> rows, long propertyId) {
    return rows.stream()
        .filter(m -> ((Number) m.get("id")).longValue() == propertyId)
        .findFirst()
        .orElseThrow();
  }

  /** is_mine 컬럼은 H2면 Boolean, MySQL이면 1/0(Number)으로 온다 — 둘 다 처리. */
  private boolean isMine(Map<String, Object> card) {
    Object v = card.get("is_mine");
    return Boolean.TRUE.equals(v) || (v instanceof Number n && n.intValue() == 1);
  }

  private void await(CountDownLatch latch) {
    try {
      if (!latch.await(5, TimeUnit.SECONDS)) {
        throw new IllegalStateException("테스트 동기화 시간이 초과되었습니다.");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("테스트 동기화가 중단되었습니다.", e);
    }
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("Offer Test " + role);
    user.setPhone("010-0000-0000");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request ownerRequest(String title) {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection(
            "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
        title,
        "역경매 제안 테스트 매물.",
        "OFFICETEL",
        "MONTHLY_RENT",
        false,
        "10 Offer Test Road",
        "Unit 101",
        37.5842,
        126.9681,
        10000000L,
        650000L,
        null,
        70000L,
        28.5,
        3,
        5,
        1,
        1,
        "2026-06-15",
        List.of(
            new PropertyForm.ImageInput("https://example.com/offer-property.jpg", "GENERAL", 0)),
        new PropertyForm.PetPolicyInput(
            true,
            List.of("DOG", "CAT"),
            "ANY",
            2,
            0L,
            true,
            true,
            true,
            true,
            false,
            true,
            "Ramp"));
  }
}
