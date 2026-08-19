package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.example.petjari.model.OfferForm;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.InterestRepository;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.example.petjari.security.oauth.KakaoOAuthUserProfile;
import org.example.petjari.util.EmailIdentityHash;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AccountDeletionLifecycleTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private AdminUserService adminUserService;
  @Autowired private ChatService chatService;
  @Autowired private OfferService offerService;
  @Autowired private PropertyService propertyService;
  @Autowired private InterestRepository interestRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;
  @Autowired private JdbcTemplate jdbcTemplate;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("본인 탈퇴는 매물·제안·채팅을 닫고 직접 식별 정보를 익명화한다")
  void selfDeletionClosesOwnedBusinessTargetsAndAnonymizesIdentity() throws Exception {
    User owner = createUser(uniqueEmail("self-owner"), "본인 탈퇴 소유자", "010-1111-2222", "USER");
    User buyer = createUser(uniqueEmail("self-buyer"), "문의 회원", "010-2222-3333", "USER");
    User agent = createUser(uniqueEmail("self-agent"), "제안 중개사", "010-3333-4444", "AGENT");
    long propertyId = createOwnerProperty(owner, "본인 탈퇴 매물");
    long evidencePropertyId = createOwnerProperty(buyer, "본인 탈퇴 거래 증적 매물");
    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);
    submitOffer(agent, propertyId);
    addInterest(owner);
    seedPersonalization(owner.getMemberId(), evidencePropertyId);
    seedRetainedEvidence(owner.getMemberId(), evidencePropertyId);
    userRepository.linkSocialAccount(
        owner.getMemberId(),
        new KakaoOAuthUserProfile("KAKAO", uniqueProviderId(), owner.getId(), owner.getName()));

    mockMvc
        .perform(delete("/api/member").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(owner)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("회원 탈퇴가 완료되었습니다."));

    assertClosedTargets(owner, buyer, agent, propertyId, roomId);
    assertAnonymized(owner);
    assertSocialEmailRemovedAndProviderTombstoneRetained(owner.getMemberId());
    assertPersonalizationRemoved(owner.getMemberId());
    assertHistoricalRowsRetained(owner.getMemberId(), propertyId, roomId, evidencePropertyId);
    assertThat(interestRepository.findByUserId(owner.getId())).isEmpty();
  }

  @Test
  @DisplayName("관리자 강제 탈퇴도 소유 매물과 탈퇴자의 대기 제안을 같은 생명주기로 닫는다")
  void adminDeletionUsesSameLifecycleForOwnedAndSubmittedOffers() {
    User admin = createUser(uniqueEmail("force-admin"), "관리자", "010-1000-1000", "ADMIN");
    User target = createUser(uniqueEmail("force-target"), "강제 탈퇴 대상", "010-2000-2000", "AGENT");
    User buyer = createUser(uniqueEmail("force-buyer"), "문의 회원", "010-3000-3000", "USER");
    User otherAgent = createUser(uniqueEmail("force-agent"), "다른 중개사", "010-4000-4000", "AGENT");
    User otherOwner = createUser(uniqueEmail("force-owner"), "다른 집주인", "010-5000-5000", "USER");

    long ownedPropertyId = createOwnerProperty(target, "강제 탈퇴 소유 매물");
    long otherPropertyId = createOwnerProperty(otherOwner, "탈퇴자가 제안한 매물");
    insertAgentProfile(target.getMemberId());
    addInterest(target);
    seedPersonalization(target.getMemberId(), otherPropertyId);
    seedRetainedEvidence(target.getMemberId(), otherPropertyId);
    long roomId = chatService.openRoom(buyer.getMemberId(), ownedPropertyId);
    submitOffer(otherAgent, ownedPropertyId);
    submitOffer(target, otherPropertyId);
    assertThat(
            jdbcTemplate.update(
                "UPDATE users SET status = 'SUSPENDED' WHERE id = ?", target.getMemberId()))
        .isEqualTo(1);
    assertThatThrownBy(() -> submitOffer(target, otherPropertyId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("현재 제안을 요청할 수 없는 계정입니다.");

    adminUserService.forceDelete(admin.getMemberId(), target.getMemberId());

    assertClosedTargets(target, buyer, otherAgent, ownedPropertyId, roomId);
    assertThat(offerStatuses(otherPropertyId)).containsExactly("CLOSED");
    assertThat(propertyService.findById(otherPropertyId)).isPresent();
    assertAnonymized(target);
    assertAgentProfileAnonymized(target.getMemberId());
    assertPersonalizationRemoved(target.getMemberId());
    assertHistoricalRowsRetained(target.getMemberId(), ownedPropertyId, roomId, otherPropertyId);
    assertThat(interestRepository.findByUserId(target.getId())).isEmpty();
    assertThat(adminUserService.findUsers(null))
        .noneMatch(summary -> summary.memberId() == target.getMemberId());
  }

  private void assertClosedTargets(
      User deletedUser, User buyer, User activeAgent, long propertyId, long roomId) {
    PropertyLifecycle property =
        jdbcTemplate.queryForObject(
            "SELECT accepting_offers, deleted_at FROM properties WHERE id = ?",
            (rs, rowNum) ->
                new PropertyLifecycle(
                    rs.getBoolean("accepting_offers"), rs.getTimestamp("deleted_at")),
            propertyId);
    assertThat(property).isNotNull();
    assertThat(property.acceptingOffers()).isFalse();
    assertThat(property.deletedAt()).isNotNull();
    assertThat(offerStatuses(propertyId)).containsOnly("CLOSED");

    assertThat(propertyService.findById(propertyId)).isEmpty();
    assertThat(offerService.availableForAgent(activeAgent.getMemberId()))
        .noneMatch(row -> ((Number) row.get("id")).longValue() == propertyId);
    assertThatThrownBy(() -> submitOffer(activeAgent, propertyId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("현재 제안을 받지 않는 매물입니다.");
    assertThatThrownBy(() -> chatService.openRoom(buyer.getMemberId(), propertyId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("매물을 찾을 수 없습니다.");
    assertThat(chatService.myRooms(buyer.getMemberId()))
        .noneMatch(row -> ((Number) row.get("id")).longValue() == roomId);
    assertThatThrownBy(() -> chatService.messages(buyer.getMemberId(), roomId, 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("채팅방을 찾을 수 없습니다.");
    assertThat(userRepository.findById(deletedUser.getId())).isEmpty();
  }

  private void assertAnonymized(User original) {
    StoredIdentity stored =
        jdbcTemplate.queryForObject(
            """
            SELECT email, identity_email_hash, password_hash, name, phone, status,
                   withdrawn_at, deleted_at
              FROM users
             WHERE id = ?
            """,
            (rs, rowNum) ->
                new StoredIdentity(
                    rs.getString("email"),
                    rs.getString("identity_email_hash"),
                    rs.getString("password_hash"),
                    rs.getString("name"),
                    rs.getString("phone"),
                    rs.getString("status"),
                    rs.getTimestamp("withdrawn_at"),
                    rs.getTimestamp("deleted_at")),
            original.getMemberId());

    assertThat(stored).isNotNull();
    assertThat(stored.email()).isEqualTo("withdrawn-user-" + original.getMemberId());
    assertThat(stored.email()).doesNotContain(original.getId());
    assertThat(stored.identityEmailHash()).isEqualTo(EmailIdentityHash.sha256(original.getId()));
    assertThat(stored.passwordHash()).isEqualTo("LOGIN-DISABLED-" + original.getMemberId());
    assertThat(stored.name()).isEqualTo("탈퇴 회원").isNotEqualTo(original.getName());
    assertThat(stored.phone()).isNull();
    assertThat(stored.status()).isEqualTo("WITHDRAWN");
    assertThat(stored.withdrawnAt()).isNotNull();
    assertThat(stored.deletedAt()).isNotNull();
    assertThat(userRepository.existsById(original.getId())).isTrue();
  }

  private void assertSocialEmailRemovedAndProviderTombstoneRetained(long memberId) {
    SocialIdentity social =
        jdbcTemplate.queryForObject(
            "SELECT provider, provider_user_id, email FROM social_accounts WHERE user_id = ?",
            (rs, rowNum) ->
                new SocialIdentity(
                    rs.getString("provider"),
                    rs.getString("provider_user_id"),
                    rs.getString("email")),
            memberId);
    assertThat(social).isNotNull();
    assertThat(social.provider()).isEqualTo("KAKAO");
    assertThat(social.providerUserId()).isNotBlank();
    assertThat(social.email()).isNull();
    assertThat(userRepository.socialAccountExists(social.provider(), social.providerUserId()))
        .isTrue();
  }

  private void assertAgentProfileAnonymized(long memberId) {
    AgentIdentity agent =
        jdbcTemplate.queryForObject(
            """
            SELECT office_name, business_registration_no, realtor_license_no,
                   office_phone, office_address, verified, verified_at
              FROM agent_profiles
             WHERE user_id = ?
            """,
            (rs, rowNum) ->
                new AgentIdentity(
                    rs.getString("office_name"),
                    rs.getString("business_registration_no"),
                    rs.getString("realtor_license_no"),
                    rs.getString("office_phone"),
                    rs.getString("office_address"),
                    rs.getBoolean("verified"),
                    rs.getTimestamp("verified_at")),
            memberId);
    assertThat(agent).isNotNull();
    assertThat(agent.officeName()).isEqualTo("탈퇴 중개사");
    assertThat(agent.businessRegistrationNo()).isNull();
    assertThat(agent.realtorLicenseNo()).isNull();
    assertThat(agent.officePhone()).isNull();
    assertThat(agent.officeAddress()).isNull();
    assertThat(agent.verified()).isFalse();
    assertThat(agent.verifiedAt()).isNull();
  }

  private void assertPersonalizationRemoved(long memberId) {
    assertThat(countByMemberId("user_pet_profiles", memberId)).isZero();
    assertThat(countByMemberId("user_pet_fit_weights", memberId)).isZero();
    assertThat(countByMemberId("property_favorites", memberId)).isZero();
    assertThat(countByMemberId("property_view_histories", memberId)).isZero();
    assertThat(countByMemberId("notifications", memberId)).isZero();
  }

  private void assertHistoricalRowsRetained(
      long memberId, long propertyId, long roomId, long evidencePropertyId) {
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE id = ?", Integer.class, memberId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM properties WHERE id = ?", Integer.class, propertyId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_rooms WHERE id = ?", Integer.class, roomId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM property_offers WHERE property_id = ?",
                Integer.class,
                propertyId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reviews WHERE user_id = ? AND property_id = ?",
                Integer.class,
                memberId,
                evidencePropertyId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reports WHERE reporter_user_id = ? AND property_id = ?",
                Integer.class,
                memberId,
                evidencePropertyId))
        .isEqualTo(1);
  }

  private int countByMemberId(String table, long memberId) {
    Integer count =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM " + table + " WHERE user_id = ?", Integer.class, memberId);
    return count == null ? 0 : count;
  }

  private List<String> offerStatuses(long propertyId) {
    return jdbcTemplate.queryForList(
        "SELECT status FROM property_offers WHERE property_id = ? ORDER BY id",
        String.class,
        propertyId);
  }

  private long createOwnerProperty(User owner, String title) {
    return propertyService.create(owner.getMemberId(), listing(title), "BY_OWNER", "빠른 입주");
  }

  private void submitOffer(User agent, long propertyId) {
    offerService.submitOffer(
        agent.getMemberId(),
        false,
        new OfferForm.Request(propertyId, 250000000L, null, 0.4, "POSSIBLE", "방문 가능합니다."));
  }

  private void addInterest(User user) {
    assertThat(
            interestRepository.add(user.getId(), "11", "서울특별시", "11110", "종로구", "11110101", "청운동"))
        .isTrue();
  }

  private void seedPersonalization(long memberId, long propertyId) {
    assertThat(
            jdbcTemplate.update(
                """
                INSERT INTO user_pet_profiles (
                    user_id, primary_pet_type, pet_size, pet_count, has_mobility_needs,
                    needs_quiet_home, needs_nearby_vet, needs_walking_space, note
                )
                VALUES (?, 'DOG', 'SMALL', 1, TRUE, FALSE, TRUE, TRUE, '삭제할 개인 메모')
                """,
                memberId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.update(
                """
                INSERT INTO user_pet_fit_weights (
                    user_id, access_weight, pet_mobility_safety_weight, veterinary_weight,
                    walking_parks_weight, daily_convenience_weight, pet_services_weight,
                    transit_weight
                )
                VALUES (?, 15, 20, 20, 15, 10, 10, 10)
                """,
                memberId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.update(
                "INSERT INTO property_favorites (user_id, property_id) VALUES (?, ?)",
                memberId,
                propertyId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.update(
                "INSERT INTO property_view_histories (user_id, property_id) VALUES (?, ?)",
                memberId,
                propertyId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.update(
                """
                INSERT INTO notifications (user_id, type, title, body, link)
                VALUES (?, 'PERSONALIZATION_TEST', '삭제할 알림', '삭제할 알림 본문', '/mypage')
                """,
                memberId))
        .isEqualTo(1);
  }

  private void seedRetainedEvidence(long memberId, long propertyId) {
    assertThat(
            jdbcTemplate.update(
                """
                INSERT INTO reviews (property_id, user_id, rating, pet_living_rating, content)
                VALUES (?, ?, 5, 5, '보존할 거래 후기')
                """,
                propertyId,
                memberId))
        .isEqualTo(1);
    assertThat(
            jdbcTemplate.update(
                """
                INSERT INTO reports (reporter_user_id, property_id, report_type, reason)
                VALUES (?, ?, 'LISTING', '보존할 신고 증적')
                """,
                memberId,
                propertyId))
        .isEqualTo(1);
  }

  private void insertAgentProfile(long memberId) {
    assertThat(
            jdbcTemplate.update(
                """
                INSERT INTO agent_profiles (
                    user_id, office_name, business_registration_no, realtor_license_no,
                    office_phone, office_address, verified, verified_at
                )
                VALUES (?, '개인 공인중개사 사무소', ?, ?, '02-123-4567',
                        '서울특별시 종로구 개인정보로 1', TRUE, CURRENT_TIMESTAMP)
                """,
                memberId,
                "BR-" + memberId,
                "LICENSE-" + memberId))
        .isEqualTo(1);
  }

  private User createUser(String email, String name, String phone, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName(name);
    user.setPhone(phone);
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private String token(User user) {
    UserSession session = new UserSession(user.getId(), user.getName(), List.of(user.getRole()));
    session.setMemberId(user.getMemberId());
    return jwtTokenProvider.issue(session).accessToken();
  }

  private String uniqueEmail(String prefix) {
    return prefix + "-" + UUID.randomUUID() + "@example.com";
  }

  private String uniqueProviderId() {
    return "provider-" + UUID.randomUUID();
  }

  private PropertyForm.Request listing(String title) {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection("11", "서울특별시", "11110", "종로구", "11110101", "청운동"),
        title,
        "회원 탈퇴 생명주기 테스트 매물입니다.",
        "OFFICETEL",
        "SALE",
        false,
        "서울특별시 종로구 청운동 10",
        "101호",
        37.5842,
        126.9681,
        null,
        null,
        300000000L,
        70000L,
        28.5,
        3,
        5,
        1,
        1,
        "2026-09-01",
        List.of(),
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
            "반려동물 안전 설비 확인"));
  }

  private record PropertyLifecycle(boolean acceptingOffers, Timestamp deletedAt) {}

  private record StoredIdentity(
      String email,
      String identityEmailHash,
      String passwordHash,
      String name,
      String phone,
      String status,
      Timestamp withdrawnAt,
      Timestamp deletedAt) {}

  private record SocialIdentity(String provider, String providerUserId, String email) {}

  private record AgentIdentity(
      String officeName,
      String businessRegistrationNo,
      String realtorLicenseNo,
      String officePhone,
      String officeAddress,
      boolean verified,
      Timestamp verifiedAt) {}
}
