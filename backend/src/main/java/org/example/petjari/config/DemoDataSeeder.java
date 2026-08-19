package org.example.petjari.config;

import java.util.ArrayList;
import java.util.List;
import org.example.petjari.model.OfferForm;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.PropertyForm.ImageInput;
import org.example.petjari.model.PropertyForm.PetPolicyInput;
import org.example.petjari.model.PropertyForm.RegionSelection;
import org.example.petjari.model.User;
import org.example.petjari.repository.ChatRepository;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.ChatService;
import org.example.petjari.service.OfferService;
import org.example.petjari.service.PropertyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 시연용 더미 매물 시더. {@code demo} 프로파일에서만 동작한다(운영/기본 프로파일에선 절대 실행되지 않음 → 진짜 데이터와 섞이지 않는다).
 *
 * <p>모든 더미 데이터는 {@code @petjari.local} 데모 계정이 소유하므로 식별·일괄 삭제가 쉽다(정리: docs/database/demo-data.md).
 * 멱등 — 데모 계정이 이미 있으면 건너뛴다. 좌표를 직접 주입해 지오코딩(외부 API) 없이 시드한다.
 *
 * <p>실행: {@code SPRING_PROFILES_ACTIVE=demo} 또는 {@code mvn spring-boot:run
 * -Dspring-boot.run.profiles=demo}.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

  private static final String DEMO_AGENT = "demo-agent@petjari.local";
  private static final String DEMO_AGENT2 = "demo-agent2@petjari.local";
  private static final String DEMO_OWNER = "demo-owner@petjari.local";

  private static final String IMG =
      "https://images.unsplash.com/photo-%s?q=80&w=1200&auto=format&fit=crop";

  // 지역(법정동코드+명). findOrCreateRegion 이 없으면 생성한다.
  private static final RegionSelection YEOKSAM =
      new RegionSelection("11", "서울특별시", "11680", "강남구", "1168010100", "역삼동");
  private static final RegionSelection HAPJEONG =
      new RegionSelection("11", "서울특별시", "11440", "마포구", "1144012000", "합정동");
  private static final RegionSelection JAMSIL =
      new RegionSelection("11", "서울특별시", "11710", "송파구", "1171010100", "잠실동");
  private static final RegionSelection JEONGJA =
      new RegionSelection("41", "경기도", "41135", "성남시 분당구", "4113510700", "정자동");
  private static final RegionSelection SANGGYE =
      new RegionSelection("11", "서울특별시", "11350", "노원구", "1135010500", "상계동");

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final PropertyService propertyService;
  private final OfferService offerService;
  private final ChatService chatService;
  private final ChatRepository chatRepository;
  private final JdbcTemplate jdbcTemplate;
  private final String demoPassword;

  public DemoDataSeeder(
      UserRepository userRepository,
      PasswordEncoder passwordEncoder,
      PropertyService propertyService,
      OfferService offerService,
      ChatService chatService,
      ChatRepository chatRepository,
      JdbcTemplate jdbcTemplate,
      @Value("${petjari.demo.password:${PETJARI_DEMO_PASSWORD:}}") String demoPassword) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.propertyService = propertyService;
    this.offerService = offerService;
    this.chatService = chatService;
    this.chatRepository = chatRepository;
    this.jdbcTemplate = jdbcTemplate;
    this.demoPassword = demoPassword;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!StringUtils.hasText(demoPassword) || demoPassword.length() < 8) {
      throw new IllegalStateException("demo 프로파일에는 8자 이상의 PETJARI_DEMO_PASSWORD가 필요합니다.");
    }
    if (userRepository.findById(DEMO_AGENT).isPresent()) {
      log.info("DEMO seed skipped — 데모 데이터가 이미 있습니다.");
      return;
    }

    long agent = createUser(DEMO_AGENT, "펫자리 데모 중개사", "AGENT");
    long agent2 = createUser(DEMO_AGENT2, "행복공인중개사", "AGENT");
    long owner = createUser(DEMO_OWNER, "펫자리 데모 집주인", "USER");

    // 중개사무소 정보(매물 상세의 '중개사무소 정보' 카드 노출용). 없으면 개인 등록자로 폴백된다.
    insertAgentProfile(
        agent,
        "펫자리공인중개사사무소",
        "11680-2024-00123",
        "가-12345",
        "02-555-1234",
        "서울특별시 강남구 테헤란로 123 4층");
    insertAgentProfile(
        agent2,
        "행복공인중개사사무소",
        "11710-2023-00045",
        "가-67890",
        "02-422-7788",
        "서울특별시 송파구 올림픽로 300 1층");

    seedPetAmenities();

    int count = 0;
    long firstAgentProperty = 0;
    for (PropertyForm.Request listing : agentListings()) {
      long id = propertyService.create(agent, listing, "BY_AGENT", null);
      if (firstAgentProperty == 0) {
        firstAgentProperty = id;
      }
      count++;
    }

    // 역경매(제안) 시연용: 집주인 직접 매물 + 중개사 2명의 경쟁 제안.
    long ownerProperty =
        propertyService.create(owner, ownerListing(), "BY_OWNER", "중개보수 할인,반려동물 정책 확인 방문,빠른 거래");
    offerService.submitOffer(
        agent,
        false,
        new OfferForm.Request(
            ownerProperty,
            905_000_000L,
            null,
            0.4,
            "POSSIBLE",
            "반려동물 허용 조건과 안전 설비를 현장에서 함께 확인해 드립니다."));
    offerService.submitOffer(
        agent2,
        false,
        new OfferForm.Request(
            ownerProperty, 920_000_000L, null, 0.3, "NEGOTIABLE", "잠실 단지 전문입니다. 중개보수 협의 가능합니다."));

    // 매너온도 — 시연용으로 다양화(당근 36.5 기본).
    chatRepository.adjustTemperature(agent, 5.8); // 42.3°C
    chatRepository.adjustTemperature(agent2, 1.9); // 38.4°C

    // 채팅 시연용 — 집주인(buyer)이 중개사 매물에 문의한 대화.
    long room = chatService.openRoom(owner, firstAgentProperty);
    chatService.send(owner, room, "안녕하세요! 이 매물 아직 거래 가능한가요?");
    chatService.send(agent, room, "네, 가능합니다 😊 언제든 방문 보실 수 있어요.");
    chatService.send(owner, room, "이번 주말에 방문할 수 있을까요?");

    log.info("DEMO seed done — BY_AGENT 매물 {}건 + 집주인 매물 1건(경쟁 제안 2건) + 채팅·매너온도.", count);
  }

  private List<PropertyForm.Request> agentListings() {
    return List.of(
        req(
            YEOKSAM,
            "역삼역 5분 신축 오피스텔",
            "역삼역 도보 5분, 풀옵션 신축 오피스텔. 반려동물 동반 입주 가능.",
            "OFFICETEL",
            "MONTHLY_RENT",
            20_000_000L,
            950_000L,
            null,
            33.5,
            8,
            15,
            1,
            1,
            37.5006,
            127.0366,
            "서울특별시 강남구 역삼동 707",
            true,
            true,
            true,
            imgs("1545324418-cc1a3fa10c00", "1502672260266-1c1ef2d93688")),
        req(
            HAPJEONG,
            "합정 한강뷰 아파트 전세",
            "한강 조망, 엘리베이터·관리실 상주. 산책 생활권이 좋은 집.",
            "APARTMENT",
            "JEONSE",
            620_000_000L,
            null,
            null,
            84.9,
            12,
            25,
            3,
            2,
            37.5495,
            126.9136,
            "서울특별시 마포구 합정동 423",
            true,
            true,
            false,
            imgs("1560448204-e02f11c3d0e2", "1493809842364-78817add7ffb")),
        req(
            JAMSIL,
            "잠실 대형견 동반 아파트 매매",
            "대형견 협의 가능, 미끄럼 방지 바닥과 발코니 안전 설비 완비.",
            "APARTMENT",
            "SALE",
            null,
            null,
            1_480_000_000L,
            114.8,
            9,
            33,
            4,
            2,
            37.5110,
            127.0980,
            "서울특별시 송파구 잠실동 40",
            true,
            true,
            true,
            imgs("1512917774080-9991f1c4c750", "1522708323590-d24dbb6b0267")),
        req(
            JEONGJA,
            "정자동 카페거리 인접 아파트",
            "분당 정자역 인근, 동물병원과 펫서비스 생활권이 가까운 아파트.",
            "APARTMENT",
            "SALE",
            null,
            null,
            1_120_000_000L,
            99.1,
            14,
            20,
            3,
            2,
            37.3660,
            127.1080,
            "경기도 성남시 분당구 정자동 178",
            true,
            true,
            false,
            imgs("1600585154340-be6161a56a0c", "1600596542815-ffad4c1539a9")),
        req(
            SANGGYE,
            "상계동 반려견 산책 친화 빌라 전세",
            "저층 세대이며 산책로가 가깝고 현관 안전문 설치 가능.",
            "VILLA",
            "JEONSE",
            230_000_000L,
            null,
            null,
            52.3,
            2,
            4,
            2,
            1,
            37.6700,
            127.0560,
            "서울특별시 노원구 상계동 1108",
            false,
            true,
            true,
            imgs("1564013799919-ab600027ffc6", "1600607687939-ce8a6c25118c")),
        req(
            YEOKSAM,
            "역삼 직주근접 원룸 월세",
            "강남 업무지구 도보권 풀옵션 원룸. 보안 우수.",
            "ROOM",
            "MONTHLY_RENT",
            10_000_000L,
            680_000L,
            null,
            23.1,
            3,
            7,
            1,
            1,
            37.4998,
            127.0345,
            "서울특별시 강남구 역삼동 825",
            false,
            false,
            false,
            imgs("1505691938895-1758d7feb511", "1502005229762-cf1b2da7c5d6")),
        req(
            HAPJEONG,
            "망원 인근 신축 오피스텔 매매",
            "신축 풀옵션, 엘리베이터·무인택배. 고양이 동반 1인 가구 추천.",
            "OFFICETEL",
            "SALE",
            null,
            null,
            410_000_000L,
            29.7,
            6,
            14,
            1,
            1,
            37.5560,
            126.9100,
            "서울특별시 마포구 합정동 376",
            true,
            true,
            true,
            imgs("1567496898669-ee935f5f647a", "1600566753086-00f18fb6b3ea")),
        req(
            JEONGJA,
            "정자동 저층 빌라 월세",
            "조용한 주택가, 주차 가능. 반려동물 동반 입주 가능.",
            "VILLA",
            "MONTHLY_RENT",
            30_000_000L,
            750_000L,
            null,
            46.8,
            1,
            4,
            2,
            1,
            37.3640,
            127.1120,
            "경기도 성남시 분당구 정자동 65",
            true,
            false,
            false,
            imgs("1568605114967-8130f3a36994", "1570129477492-45c003edd2be")));
  }

  private PropertyForm.Request ownerListing() {
    return req(
        JAMSIL,
        "[집주인 직접] 잠실 역세권 아파트 매매",
        "집주인이 직접 내놓은 매물입니다. 여러 중개사의 제안을 받고 있습니다.",
        "APARTMENT",
        "SALE",
        null,
        null,
        1_350_000_000L,
        109.2,
        17,
        27,
        3,
        2,
        37.5125,
        127.1000,
        "서울특별시 송파구 잠실동 27",
        true,
        true,
        true,
        imgs("1600047509807-ba8f99d2cdde", "1600585154340-be6161a56a0c"));
  }

  private PropertyForm.Request req(
      RegionSelection region,
      String title,
      String description,
      String type,
      String trade,
      Long deposit,
      Long monthly,
      Long sale,
      double areaM2,
      int floor,
      int totalFloors,
      int rooms,
      int baths,
      double lat,
      double lng,
      String address,
      Boolean elevator,
      Boolean petAllowed,
      Boolean petSafe,
      List<ImageInput> images) {
    return new PropertyForm.Request(
        region,
        title,
        description,
        type,
        trade,
        false,
        address,
        "",
        lat,
        lng,
        deposit,
        monthly,
        sale,
        120_000L,
        areaM2,
        floor,
        totalFloors,
        rooms,
        baths,
        "2026-07-01",
        images,
        new PetPolicyInput(
            petAllowed,
            petAllowed ? List.of("DOG", "CAT") : List.of(),
            petAllowed ? "ANY" : null,
            petAllowed ? 2 : 0,
            petAllowed ? 2_000_000L : 0L,
            elevator,
            petSafe,
            petSafe,
            petSafe,
            petSafe,
            petSafe,
            petAllowed ? "데모용 반려동물 입주 정책" : "반려동물 입주 불가"));
  }

  private void seedPetAmenities() {
    insertPetAmenity(
        "demo-vet-gangnam", "펫자리 24시 동물병원", "VETERINARY", "서울특별시 강남구 역삼동 707", 37.5009, 127.0362);
    insertPetAmenity(
        "demo-park-gangnam", "역삼 반려견 산책정원", "WALKING_PARK", "서울특별시 강남구 역삼동 708", 37.5012, 127.0348);
    insertPetAmenity(
        "demo-service-gangnam", "멍냥 케어센터", "PET_SERVICE", "서울특별시 강남구 역삼동 706", 37.4999, 127.0359);
    insertPetAmenity(
        "demo-vet-maple", "합정 동물의료센터", "VETERINARY", "서울특별시 마포구 합정동 423", 37.5501, 126.9140);
    insertPetAmenity(
        "demo-park-maple", "한강 반려동물 산책길", "WALKING_PARK", "서울특별시 마포구 합정동 424", 37.5489, 126.9128);
    insertPetAmenity(
        "demo-vet-jamsil", "잠실 반려동물병원", "VETERINARY", "서울특별시 송파구 잠실동 40", 37.5120, 127.0990);
    insertPetAmenity(
        "demo-service-jamsil", "잠실 펫그루밍", "PET_SERVICE", "서울특별시 송파구 잠실동 41", 37.5115, 127.1005);
    insertPetAmenity(
        "demo-park-bundang",
        "정자 반려견 산책공원",
        "WALKING_PARK",
        "경기도 성남시 분당구 정자동 178",
        37.3654,
        127.1090);
    insertPetAmenity(
        "demo-vet-bundang", "정자동물메디컬센터", "VETERINARY", "경기도 성남시 분당구 정자동 177", 37.3663, 127.1074);
    insertPetAmenity(
        "demo-service-nowon", "상계 펫돌봄", "PET_SERVICE", "서울특별시 노원구 상계동 1108", 37.6696, 127.0554);
  }

  private void insertPetAmenity(
      String externalId,
      String name,
      String type,
      String address,
      double latitude,
      double longitude) {
    jdbcTemplate.update(
        "INSERT INTO facilities (facility_type, external_id, name, address, latitude, longitude,"
            + " attributes, source) VALUES (?, ?, ?, ?, ?, ?, JSON_OBJECT('subType', ?), 'DEMO') ON"
            + " DUPLICATE KEY UPDATE name = VALUES(name), address = VALUES(address), latitude ="
            + " VALUES(latitude), longitude = VALUES(longitude), updated_at = CURRENT_TIMESTAMP(6)",
        type,
        externalId,
        name,
        address,
        latitude,
        longitude,
        type);
  }

  private List<ImageInput> imgs(String... photoIds) {
    List<ImageInput> images = new ArrayList<>();
    for (int i = 0; i < photoIds.length; i++) {
      images.add(new ImageInput(String.format(IMG, photoIds[i]), "GENERAL", i));
    }
    return images;
  }

  private void insertAgentProfile(
      long userId,
      String officeName,
      String businessRegistrationNo,
      String realtorLicenseNo,
      String officePhone,
      String officeAddress) {
    jdbcTemplate.update(
        "INSERT INTO agent_profiles (user_id, office_name, business_registration_no,"
            + " realtor_license_no, office_phone, office_address, verified, verified_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, TRUE, CURRENT_TIMESTAMP(6))",
        userId,
        officeName,
        businessRegistrationNo,
        realtorLicenseNo,
        officePhone,
        officeAddress);
  }

  private long createUser(String email, String name, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(demoPassword));
    user.setName(name);
    user.setPhone("010-0000-0000");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow().getMemberId();
  }
}
