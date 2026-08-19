package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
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
class PropertyViewHistoryServiceTest {

  @Autowired private PropertyViewHistoryService propertyViewHistoryService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("A member can load recently viewed properties")
  void loadsRecentlyViewedProperties() throws InterruptedException {
    User member = createUser("recent-member@example.com", "USER");
    User agent = createUser("recent-agent@example.com", "AGENT");
    long firstPropertyId = propertyService.create(agent.getMemberId(), request(1));
    long secondPropertyId = propertyService.create(agent.getMemberId(), request(2));

    propertyViewHistoryService.recordView(member.getMemberId(), firstPropertyId);
    propertyViewHistoryService.recordView(member.getMemberId(), secondPropertyId);
    Thread.sleep(5);
    propertyViewHistoryService.recordView(member.getMemberId(), firstPropertyId);

    assertThat(propertyViewHistoryService.findRecentProperties(member.getMemberId(), 20))
        .extracting(Property::id)
        .containsExactly(firstPropertyId, secondPropertyId);
  }

  @Test
  @DisplayName("Recently viewed properties keep only the latest 30 per member")
  void keepsOnlyLatestThirtyProperties() {
    User member = createUser("recent-limit-member@example.com", "USER");
    User agent = createUser("recent-limit-agent@example.com", "AGENT");
    List<Long> propertyIds = new ArrayList<>();

    for (int i = 1; i <= 31; i++) {
      long propertyId = propertyService.create(agent.getMemberId(), request(i + 100));
      propertyIds.add(propertyId);
      propertyViewHistoryService.recordView(member.getMemberId(), propertyId);
    }

    List<Long> recentIds =
        propertyViewHistoryService.findRecentProperties(member.getMemberId(), 100).stream()
            .map(Property::id)
            .toList();

    assertThat(recentIds).hasSize(30);
    assertThat(recentIds).doesNotContain(propertyIds.get(0));
    assertThat(recentIds).contains(propertyIds.get(30));
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("Recent Test User");
    user.setPhone("010-1234-5678");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request request(int index) {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection(
            "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
        "Recent Test Property " + index,
        "Property for recent view history tests.",
        "OFFICETEL",
        "MONTHLY_RENT",
        false,
        "10 Cheongun-dong, Jongno-gu, Seoul",
        "Unit " + index,
        37.5842 + index * 0.00001,
        126.9681 + index * 0.00001,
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
            new PropertyForm.ImageInput(
                "https://example.com/recent-property-" + index + ".jpg", "GENERAL", 0)),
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
            "Ramp included"));
  }
}
