package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.example.petjari.model.PetProfile;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.PropertyRecommendation;
import org.example.petjari.model.PropertyRecommendationResponse;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class RecommendationServiceTest {

  @Autowired private RecommendationService recommendationService;
  @Autowired private PropertyService propertyService;
  @Autowired private FavoriteService favoriteService;
  @Autowired private PropertyViewHistoryService propertyViewHistoryService;
  @Autowired private PetProfileService petProfileService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JdbcTemplate jdbcTemplate;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @BeforeEach
  void cleanDatabase() {
    jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY FALSE");
    List.of(
            "chat_messages",
            "chat_rooms",
            "reports",
            "notifications",
            "property_options",
            "property_offers",
            "property_view_histories",
            "property_favorites",
            "reviews",
            "property_images",
            "property_pet_policies",
            "property_pet_fit_scores",
            "user_pet_fit_weights",
            "user_pet_profiles",
            "properties",
            "agent_profiles",
            "users",
            "regions",
            "transaction_deals",
            "buildings",
            "facilities",
            "sync_dead_letters",
            "sync_jobs")
        .forEach(table -> jdbcTemplate.execute("TRUNCATE TABLE " + table + " RESTART IDENTITY"));
    jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY TRUE");
  }

  @Test
  @DisplayName("Favorites and recent views drive rule-based recommendations with reasons")
  void recommendsSimilarPropertiesWithReasons() {
    User member = createUser("recommend-member@example.com", "USER");
    User agent = createUser("recommend-agent@example.com", "AGENT");
    long seedId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Recommendation Seed",
                new PropertyForm.RegionSelection(
                    "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
                "OFFICETEL",
                "MONTHLY_RENT",
                10000000L,
                650000L,
                null,
                28.5,
                37.5842,
                126.9681));
    long expectedId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Recommendation Match",
                new PropertyForm.RegionSelection(
                    "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
                "OFFICETEL",
                "MONTHLY_RENT",
                11000000L,
                670000L,
                null,
                29.0,
                37.5843,
                126.9682));
    long otherId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Recommendation Other",
                new PropertyForm.RegionSelection(
                    "26", "Busan", "26440", "Gangseo-gu", "26440101", "Myeongji-dong"),
                "APARTMENT",
                "SALE",
                null,
                null,
                450000000L,
                84.0,
                35.1021,
                128.9295));

    favoriteService.add(member.getMemberId(), seedId);
    propertyViewHistoryService.recordView(member.getMemberId(), seedId);

    PropertyRecommendationResponse response =
        recommendationService.recommend(member.getMemberId(), 50, null);

    assertThat(response.profile().favoriteCount()).isEqualTo(1);
    assertThat(response.profile().recentCount()).isEqualTo(1);
    assertThat(response.recommendations()).isNotEmpty();

    List<Long> recommendedIds =
        response.recommendations().stream().map(r -> r.property().id()).toList();
    // 관심·최근 신호(seed)는 추천에서 제외된다.
    assertThat(recommendedIds).doesNotContain(seedId);
    // 유사 매물(Match)은 추천에 포함되고, 비유사 매물(Other)보다 앞선다.
    // ('정확히 1등'은 단언하지 않는다 — 공유 H2에 다른 테스트가 남긴 매물이 후보에 섞일 수 있어서.)
    assertThat(recommendedIds).contains(expectedId);
    int matchRank = recommendedIds.indexOf(expectedId);
    int otherRank = recommendedIds.indexOf(otherId);
    assertThat(otherRank == -1 || matchRank < otherRank)
        .as("유사 매물(Match)이 비유사 매물(Other)보다 상위로 추천되어야 함")
        .isTrue();

    PropertyRecommendation matchRecommendation =
        response.recommendations().stream()
            .filter(recommendation -> recommendation.property().id() == expectedId)
            .findFirst()
            .orElseThrow();
    assertThat(matchRecommendation.reasons()).isNotEmpty();
    assertThat(matchRecommendation.debug().favoriteSimilarity()).isGreaterThan(0);
    assertThat(matchRecommendation.debug().recentSimilarity()).isGreaterThan(0);
  }

  @Test
  @DisplayName("Cold-start recommendations still return active properties with debug reasons")
  void returnsColdStartRecommendations() {
    User member = createUser("recommend-cold-member@example.com", "USER");
    User agent = createUser("recommend-cold-agent@example.com", "AGENT");
    long propertyId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Cold Start Recommendation",
                new PropertyForm.RegionSelection(
                    "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
                "VILLA",
                "JEONSE",
                200000000L,
                null,
                null,
                42.0,
                37.5844,
                126.9683));
    long staleZeroCountId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Cold Start Invalid Policy",
                new PropertyForm.RegionSelection(
                    "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
                "VILLA",
                "JEONSE",
                210000000L,
                null,
                null,
                43.0,
                37.5844,
                126.9683));
    jdbcTemplate.update(
        "UPDATE property_pet_policies SET max_pet_count = 0 WHERE property_id = ?",
        staleZeroCountId);

    PropertyRecommendationResponse response =
        recommendationService.recommend(member.getMemberId(), 10, null);

    assertThat(response.profile().coldStart()).isTrue();
    assertThat(response.recommendations())
        .anyMatch(recommendation -> recommendation.property().id() == propertyId);
    assertThat(response.recommendations())
        .noneMatch(recommendation -> recommendation.property().id() == staleZeroCountId);
    assertThat(response.recommendations().get(0).reasons())
        .anyMatch(reason -> reason.contains("최근/관심 기록이 없어"));
  }

  @Test
  @DisplayName("거래유형 필터가 지정되면 다른 거래유형 매물은 추천에서 제외된다")
  void filtersByTradeType() {
    User member = createUser("recommend-trade-member@example.com", "USER");
    User agent = createUser("recommend-trade-agent@example.com", "AGENT");
    long jeonseId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Trade Filter Jeonse",
                new PropertyForm.RegionSelection(
                    "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
                "VILLA",
                "JEONSE",
                180000000L,
                null,
                null,
                40.0,
                37.5845,
                126.9684));
    long saleId =
        propertyService.create(
            agent.getMemberId(),
            request(
                "Trade Filter Sale",
                new PropertyForm.RegionSelection(
                    "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
                "APARTMENT",
                "SALE",
                null,
                null,
                500000000L,
                84.0,
                37.5846,
                126.9685));

    PropertyRecommendationResponse response =
        recommendationService.recommend(member.getMemberId(), 50, "JEONSE");

    List<Long> recommendedIds =
        response.recommendations().stream().map(r -> r.property().id()).toList();
    assertThat(recommendedIds).contains(jeonseId);
    assertThat(recommendedIds).doesNotContain(saleId);
    assertThat(response.recommendations())
        .allMatch(recommendation -> "JEONSE".equals(recommendation.property().tradeType()));
  }

  @Test
  @DisplayName("반려동물 불가 및 프로필과 충돌하는 정책은 추천 후보에서 제외한다")
  void excludesPolicyIncompatibleProperties() {
    User member = createUser("recommend-policy-member@example.com", "USER");
    User agent = createUser("recommend-policy-agent@example.com", "AGENT");
    petProfileService.save(
        member.getMemberId(),
        new PetProfile.Request("DOG", "LARGE", 2, false, false, true, true, null));

    PropertyForm.Request base =
        request(
            "Policy Compatible",
            new PropertyForm.RegionSelection(
                "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
            "APARTMENT",
            "JEONSE",
            250000000L,
            null,
            null,
            84.0,
            37.5847,
            126.9686);
    long compatibleId =
        propertyService.create(
            agent.getMemberId(),
            withPetPolicy(
                base,
                new PropertyForm.PetPolicyInput(
                    true,
                    List.of("DOG"),
                    "LARGE",
                    3,
                    0L,
                    true,
                    true,
                    true,
                    true,
                    false,
                    true,
                    null)));
    long disallowedId =
        propertyService.create(
            agent.getMemberId(),
            withPetPolicy(
                base,
                new PropertyForm.PetPolicyInput(
                    false,
                    List.of("DOG"),
                    "LARGE",
                    3,
                    500000L,
                    true,
                    true,
                    true,
                    true,
                    false,
                    true,
                    "반려동물 입주 불가")));
    long typeSizeCountConflictId =
        propertyService.create(
            agent.getMemberId(),
            withPetPolicy(
                base,
                new PropertyForm.PetPolicyInput(
                    true,
                    List.of("CAT"),
                    "SMALL",
                    1,
                    0L,
                    true,
                    true,
                    true,
                    true,
                    false,
                    true,
                    null)));
    long staleZeroCountId =
        propertyService.create(
            agent.getMemberId(),
            withPetPolicy(
                base,
                new PropertyForm.PetPolicyInput(
                    true,
                    List.of("DOG"),
                    "LARGE",
                    2,
                    0L,
                    true,
                    true,
                    true,
                    true,
                    false,
                    true,
                    null)));
    jdbcTemplate.update(
        "UPDATE property_pet_policies SET max_pet_count = 0 WHERE property_id = ?",
        staleZeroCountId);
    long staleIncompletePolicyId =
        propertyService.create(
            agent.getMemberId(),
            withPetPolicy(
                base,
                new PropertyForm.PetPolicyInput(
                    true,
                    List.of("DOG"),
                    "LARGE",
                    2,
                    0L,
                    true,
                    true,
                    true,
                    true,
                    false,
                    true,
                    null)));
    jdbcTemplate.update(
        "UPDATE property_pet_policies SET allowed_pet_types = '', max_pet_size = NULL WHERE"
            + " property_id = ?",
        staleIncompletePolicyId);
    long unknownPolicyId =
        propertyService.create(
            agent.getMemberId(),
            withPetPolicy(
                base,
                new PropertyForm.PetPolicyInput(
                    null,
                    List.of(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    "허용 여부 확인 필요")));

    List<Long> recommendedIds =
        recommendationService.recommend(member.getMemberId(), 50, null).recommendations().stream()
            .map(recommendation -> recommendation.property().id())
            .toList();

    assertThat(recommendedIds).contains(compatibleId);
    assertThat(recommendedIds)
        .doesNotContain(
            disallowedId,
            typeSizeCountConflictId,
            staleZeroCountId,
            staleIncompletePolicyId,
            unknownPolicyId);
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("Recommendation Test User");
    user.setPhone("010-1234-5678");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request request(
      String title,
      PropertyForm.RegionSelection region,
      String propertyType,
      String tradeType,
      Long depositAmount,
      Long monthlyRent,
      Long saleAmount,
      Double areaM2,
      Double latitude,
      Double longitude) {
    return new PropertyForm.Request(
        region,
        title,
        "Property for recommendation tests.",
        propertyType,
        tradeType,
        false,
        "10 Recommendation Test Road",
        "Unit 101",
        latitude,
        longitude,
        depositAmount,
        monthlyRent,
        saleAmount,
        70000L,
        areaM2,
        3,
        5,
        1,
        1,
        "2026-06-15",
        List.of(
            new PropertyForm.ImageInput(
                "https://example.com/recommendation-property.jpg", "GENERAL", 0)),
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
            "Pet policy verified"));
  }

  private PropertyForm.Request withPetPolicy(
      PropertyForm.Request request, PropertyForm.PetPolicyInput policy) {
    return new PropertyForm.Request(
        request.region(),
        request.title(),
        request.description(),
        request.propertyType(),
        request.tradeType(),
        request.sold(),
        request.address(),
        request.addressDetail(),
        request.latitude(),
        request.longitude(),
        request.depositAmount(),
        request.monthlyRent(),
        request.saleAmount(),
        request.maintenanceFee(),
        request.areaM2(),
        request.floor(),
        request.totalFloors(),
        request.roomCount(),
        request.bathroomCount(),
        request.availableFrom(),
        request.images(),
        policy,
        request.options());
  }
}
