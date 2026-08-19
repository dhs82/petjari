package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.Property;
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
class FavoriteServiceTest {

  @Autowired private FavoriteService favoriteService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("회원은 판매중 매물을 관심매물로 등록할 수 있다")
  void addsAvailablePropertyToFavorites() {
    User member = createUser("favorite-member@example.com", "USER");
    User agent = createUser("favorite-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request(false));

    boolean added = favoriteService.add(member.getMemberId(), propertyId);
    boolean duplicate = favoriteService.add(member.getMemberId(), propertyId);

    assertThat(added).isTrue();
    assertThat(duplicate).isFalse();
    assertThat(favoriteService.findPropertyIds(member.getMemberId())).containsExactly(propertyId);
    assertThat(favoriteService.findProperties(member.getMemberId()))
        .extracting(Property::id)
        .containsExactly(propertyId);
  }

  @Test
  @DisplayName("거래완료 매물은 관심매물로 등록할 수 없다")
  void rejectsSoldPropertyFavorites() {
    User member = createUser("favorite-sold-member@example.com", "USER");
    User agent = createUser("favorite-sold-agent@example.com", "AGENT");
    long soldPropertyId = propertyService.create(agent.getMemberId(), request(true));

    assertThatThrownBy(() -> favoriteService.add(member.getMemberId(), soldPropertyId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("판매중 매물만 관심매물로 등록할 수 있습니다.");
  }

  @Test
  @DisplayName("좌표가 없는 판매중 매물도 주소 좌표 변환 후 관심매물로 등록할 수 있다")
  void addsGeocodedAvailablePropertyToFavorites() {
    User member = createUser("favorite-geocode-member@example.com", "USER");
    User agent = createUser("favorite-geocode-agent@example.com", "AGENT");
    when(addressGeocodingService.findCoordinates("서울특별시 종로구 청운동 10"))
        .thenReturn(Optional.of(new AddressGeocodingService.Coordinates(37.5842, 126.9681)));

    long propertyId = propertyService.create(agent.getMemberId(), requestWithoutCoordinates());

    assertThat(favoriteService.add(member.getMemberId(), propertyId)).isTrue();
  }

  @Test
  @DisplayName("회원은 관심매물에서 매물을 삭제할 수 있다")
  void deletesFavoriteProperty() {
    User member = createUser("favorite-delete-member@example.com", "USER");
    User agent = createUser("favorite-delete-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request(false));
    favoriteService.add(member.getMemberId(), propertyId);

    favoriteService.delete(member.getMemberId(), propertyId);

    assertThat(favoriteService.findPropertyIds(member.getMemberId())).isEmpty();
    assertThat(favoriteService.findProperties(member.getMemberId())).isEmpty();
  }

  @Test
  @DisplayName("비공개로 전환된 매물은 기존 관심 목록에서도 숨긴다")
  void hidesUnpublishedFavoriteProperty() {
    User member = createUser("favorite-hidden-member@example.com", "USER");
    User agent = createUser("favorite-hidden-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request(false));
    favoriteService.add(member.getMemberId(), propertyId);
    propertyService.updateAdminStatus(
        propertyId, new AdminProperty.StatusUpdateRequest("REJECTED", "정책 증빙 부족"));

    assertThat(favoriteService.findPropertyIds(member.getMemberId())).isEmpty();
    assertThat(favoriteService.findProperties(member.getMemberId())).isEmpty();
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("관심매물 테스트");
    user.setPhone("010-1234-5678");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request request(boolean sold) {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection("11", "서울특별시", "11110", "종로구", "11110101", "청운동"),
        sold ? "거래완료 관심 테스트 매물" : "판매중 관심 테스트 매물",
        "관심매물 테스트용 매물입니다.",
        "OFFICETEL",
        "MONTHLY_RENT",
        sold,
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
            new PropertyForm.ImageInput("https://example.com/favorite-property.jpg", "GENERAL", 0)),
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
            "미끄럼 방지 바닥 포함"));
  }

  private PropertyForm.Request requestWithoutCoordinates() {
    PropertyForm.Request request = request(false);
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
}
