package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.ManagedProperty;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class PropertyServiceTest {

  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("중개사는 매물을 등록한 뒤 관리 목록과 상세에서 다시 조회할 수 있다")
  void createsAndLoadsManagedProperty() {
    User agent = new User();
    agent.setEmail("agent-test@example.com");
    agent.setPasswordHash(passwordEncoder.encode("pass1234"));
    agent.setName("테스트 중개사");
    agent.setPhone("010-2222-3333");
    agent.setRole("AGENT");
    agent.setStatus("ACTIVE");
    userRepository.save(agent);

    User savedAgent = userRepository.findById("agent-test@example.com").orElseThrow();

    long propertyId = propertyService.create(savedAgent.getMemberId(), request());

    List<ManagedProperty.Summary> summaries =
        propertyService.findManagedByAgentUserId(savedAgent.getMemberId());
    assertThat(summaries).hasSize(1);
    assertThat(summaries.get(0).id()).isEqualTo(propertyId);
    assertThat(summaries.get(0).status()).isEqualTo("ACTIVE");

    ManagedProperty.Detail detail =
        propertyService.findManagedById(savedAgent.getMemberId(), propertyId).orElseThrow();
    assertThat(detail.title()).isEqualTo("청운동 테스트 매물");
    assertThat(detail.region().sidoCode()).isEqualTo("11");
    assertThat(detail.region().sigunguCode()).isEqualTo("11110");
    assertThat(detail.region().dongCode()).isEqualTo("11110101");
    assertThat(detail.images()).hasSize(2);
    assertThat(detail.petPolicy().petAllowed()).isTrue();
    assertThat(detail.petPolicy().allowedPetTypes()).containsExactly("DOG", "CAT");
    assertThat(detail.petPolicy().hasElevator()).isTrue();
    assertThat(detail.petPolicy().hasNonSlipFloor()).isTrue();
  }

  @Test
  @DisplayName("좌표가 비어 있으면 주소를 좌표로 변환해 매물에 저장한다")
  void geocodesAddressWhenCoordinatesAreMissing() {
    User agent = new User();
    agent.setEmail("agent-geocode-test@example.com");
    agent.setPasswordHash(passwordEncoder.encode("pass1234"));
    agent.setName("좌표 테스트 중개사");
    agent.setPhone("010-4444-5555");
    agent.setRole("AGENT");
    agent.setStatus("ACTIVE");
    userRepository.save(agent);

    User savedAgent = userRepository.findById("agent-geocode-test@example.com").orElseThrow();
    when(addressGeocodingService.findCoordinates("서울특별시 종로구 청운동 10"))
        .thenReturn(Optional.of(new AddressGeocodingService.Coordinates(37.5842, 126.9681)));

    long propertyId = propertyService.create(savedAgent.getMemberId(), requestWithoutCoordinates());

    ManagedProperty.Detail detail =
        propertyService.findManagedById(savedAgent.getMemberId(), propertyId).orElseThrow();
    assertThat(detail.latitude()).isCloseTo(37.5842, within(0.0000001));
    assertThat(detail.longitude()).isCloseTo(126.9681, within(0.0000001));
    verify(addressGeocodingService).findCoordinates("서울특별시 종로구 청운동 10");
  }

  @Test
  @DisplayName("관리자는 전체 매물 상태를 변경하고 강제 삭제할 수 있다")
  void adminUpdatesStatusAndForceDeletesProperty() {
    User agent = new User();
    agent.setEmail("agent-admin-test@example.com");
    agent.setPasswordHash(passwordEncoder.encode("pass1234"));
    agent.setName("관리자 테스트 중개사");
    agent.setPhone("010-6666-7777");
    agent.setRole("AGENT");
    agent.setStatus("ACTIVE");
    userRepository.save(agent);

    User savedAgent = userRepository.findById("agent-admin-test@example.com").orElseThrow();
    long propertyId = propertyService.create(savedAgent.getMemberId(), request());

    assertThat(propertyService.findAdminManaged(null))
        .anySatisfy(summary -> assertThat(summary.id()).isEqualTo(propertyId));

    propertyService.updateAdminStatus(
        propertyId, new AdminProperty.StatusUpdateRequest("PENDING", null));
    assertThat(propertyService.findAdminManaged("PENDING"))
        .anySatisfy(summary -> assertThat(summary.id()).isEqualTo(propertyId));

    assertThatThrownBy(
            () ->
                propertyService.updateAdminStatus(
                    propertyId, new AdminProperty.StatusUpdateRequest("REJECTED", "  ")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("반려 사유를 입력해주세요.");

    propertyService.updateAdminStatus(
        propertyId, new AdminProperty.StatusUpdateRequest("REJECTED", "사진 정보가 부족합니다."));
    AdminProperty.Summary rejected =
        propertyService.findAdminManaged("REJECTED").stream()
            .filter(summary -> summary.id() == propertyId)
            .findFirst()
            .orElseThrow();
    assertThat(rejected.rejectionReason()).isEqualTo("사진 정보가 부족합니다.");

    propertyService.forceDelete(propertyId);
    assertThat(propertyService.findAdminManaged(null))
        .noneMatch(summary -> summary.id() == propertyId);
  }

  @Test
  @DisplayName("반려동물 허용 정책에는 종류·크기·마릿수가 모두 필요하다")
  void rejectsIncompleteAllowedPetPolicy() {
    PropertyForm.Request valid = request();
    PropertyForm.Request invalid =
        new PropertyForm.Request(
            valid.region(),
            valid.title(),
            valid.description(),
            valid.propertyType(),
            valid.tradeType(),
            valid.sold(),
            valid.address(),
            valid.addressDetail(),
            valid.latitude(),
            valid.longitude(),
            valid.depositAmount(),
            valid.monthlyRent(),
            valid.saleAmount(),
            valid.maintenanceFee(),
            valid.areaM2(),
            valid.floor(),
            valid.totalFloors(),
            valid.roomCount(),
            valid.bathroomCount(),
            valid.availableFrom(),
            valid.images(),
            new PropertyForm.PetPolicyInput(
                true, List.of(), null, null, 0L, true, true, true, true, false, true, null));

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> propertyService.create(1L, invalid))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("반려동물 종류");
  }

  @Test
  @DisplayName("반려동물 허용 정책의 종류·크기·마릿수 조합을 서비스 경계에서도 검증한다")
  void rejectsImpossibleAllowedPetPolicyCombinations() {
    PropertyForm.Request valid = request();

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () ->
                propertyService.create(
                    1L,
                    withPetPolicy(
                        valid,
                        new PropertyForm.PetPolicyInput(
                            true,
                            List.of("BIRD"),
                            "ANY",
                            2,
                            0L,
                            true,
                            true,
                            true,
                            true,
                            false,
                            true,
                            null))))
        .hasMessageContaining("지원하지 않는 반려동물 종류");

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () ->
                propertyService.create(
                    1L,
                    withPetPolicy(
                        valid,
                        new PropertyForm.PetPolicyInput(
                            true,
                            List.of("DOG"),
                            null,
                            2,
                            0L,
                            true,
                            true,
                            true,
                            true,
                            false,
                            true,
                            null))))
        .hasMessageContaining("반려동물 크기");

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () ->
                propertyService.create(
                    1L,
                    withPetPolicy(
                        valid,
                        new PropertyForm.PetPolicyInput(
                            true,
                            List.of("DOG"),
                            "ANY",
                            0,
                            0L,
                            true,
                            true,
                            true,
                            true,
                            false,
                            true,
                            null))))
        .hasMessageContaining("1마리 이상");
  }

  @Test
  @DisplayName("반려동물 불가 정책의 허용 종류·크기·마릿수·추가 보증금은 저장 전에 정규화한다")
  void normalizesDependentFieldsForDisallowedPolicy() {
    User agent = new User();
    agent.setEmail("agent-policy-normalize@example.com");
    agent.setPasswordHash(passwordEncoder.encode("pass1234"));
    agent.setName("정책 정규화 중개사");
    agent.setPhone("010-8888-9999");
    agent.setRole("AGENT");
    agent.setStatus("ACTIVE");
    userRepository.save(agent);
    User savedAgent = userRepository.findById(agent.getEmail()).orElseThrow();

    PropertyForm.PetPolicyInput disallowed =
        new PropertyForm.PetPolicyInput(
            false,
            List.of("DOG"),
            "LARGE",
            3,
            900000L,
            true,
            true,
            true,
            true,
            false,
            true,
            "현재 입주 불가");
    long propertyId =
        propertyService.create(savedAgent.getMemberId(), withPetPolicy(request(), disallowed));

    PropertyForm.PetPolicyInput stored =
        propertyService
            .findManagedById(savedAgent.getMemberId(), propertyId)
            .orElseThrow()
            .petPolicy();
    assertThat(stored.petAllowed()).isFalse();
    assertThat(stored.allowedPetTypes()).isEmpty();
    assertThat(stored.maxPetSize()).isNull();
    assertThat(stored.maxPetCount()).isZero();
    assertThat(stored.extraDeposit()).isZero();
  }

  @Test
  @DisplayName("매물 사진은 최대 5장과 공식 HTTPS 호스트·GENERAL 유형만 허용한다")
  void validatesImageCollectionAndUrlPolicy() {
    PropertyForm.Request valid = request();
    List<PropertyForm.ImageInput> sixImages =
        java.util.stream.IntStream.range(0, 6)
            .mapToObj(
                index ->
                    new PropertyForm.ImageInput(
                        "https://example.com/property-" + index + ".jpg", "GENERAL", index))
            .toList();

    assertThatThrownBy(() -> propertyService.create(1L, withImages(valid, sixImages)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("매물 사진은 최대 5장까지 등록할 수 있습니다.");
    assertThatThrownBy(
            () ->
                propertyService.create(
                    1L,
                    withImages(
                        valid,
                        List.of(
                            new PropertyForm.ImageInput(
                                "https://tracker.invalid/pixel.gif", "GENERAL", 0)))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("허용되지 않은 매물 사진 호스트입니다.");
    assertThatThrownBy(
            () ->
                propertyService.create(
                    1L,
                    withImages(
                        valid,
                        List.of(
                            new PropertyForm.ImageInput(
                                "http://example.com/property.jpg", "GENERAL", 0)))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("매물 사진은 허용된 HTTPS URL만 사용할 수 있습니다.");
    assertThatThrownBy(
            () ->
                propertyService.create(
                    1L,
                    withImages(
                        valid,
                        List.of(
                            new PropertyForm.ImageInput(
                                "https://example.com/property.jpg", "THUMBNAIL", 0)))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("매물 사진 유형은 GENERAL만 지원합니다.");
  }

  private PropertyForm.Request request() {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection("11", "서울특별시", "11110", "종로구", "11110101", "청운동"),
        "청운동 테스트 매물",
        "관리 화면 테스트용 매물입니다.",
        "OFFICETEL",
        "MONTHLY_RENT",
        false,
        "서울특별시 종로구 청운동 10",
        "101호",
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
            new PropertyForm.ImageInput("https://example.com/property-1.jpg", "GENERAL", 0),
            new PropertyForm.ImageInput("https://example.com/property-2.jpg", "GENERAL", 1)),
        new PropertyForm.PetPolicyInput(
            true,
            List.of("DOG", "CAT"),
            "ANY",
            2,
            1_000_000L,
            true,
            true,
            true,
            true,
            false,
            true,
            "반려동물 정책 확인 완료"));
  }

  private PropertyForm.Request requestWithoutCoordinates() {
    PropertyForm.Request request = request();
    return new PropertyForm.Request(
        request.region(),
        request.title(),
        request.description(),
        request.propertyType(),
        request.tradeType(),
        request.sold(),
        request.address(),
        request.addressDetail(),
        null,
        null,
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
        request.petPolicy());
  }

  private PropertyForm.Request withPetPolicy(
      PropertyForm.Request request, PropertyForm.PetPolicyInput petPolicy) {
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
        petPolicy,
        request.options());
  }

  private PropertyForm.Request withImages(
      PropertyForm.Request request, List<PropertyForm.ImageInput> images) {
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
        images,
        request.petPolicy(),
        request.options());
  }
}
