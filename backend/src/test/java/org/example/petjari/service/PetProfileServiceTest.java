package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.petjari.model.PetProfile;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class PetProfileServiceTest {

  @Autowired private PetProfileService petProfileService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  @Test
  void returnsEmptyThenPersistsHouseholdPetProfile() {
    User user = new User();
    user.setEmail("pet-profile-" + System.nanoTime() + "@example.com");
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("반려가구");
    user.setRole("USER");
    user.setStatus("ACTIVE");
    userRepository.save(user);
    long userId = userRepository.findById(user.getEmail()).orElseThrow().getMemberId();

    assertThat(petProfileService.get(userId).primaryPetType()).isNull();

    PetProfile.Response saved =
        petProfileService.save(
            userId, new PetProfile.Request("BOTH", "MIXED", 2, true, true, true, true, "노령견과 고양이"));

    assertThat(saved.primaryPetType()).isEqualTo("BOTH");
    assertThat(saved.petSize()).isEqualTo("MIXED");
    assertThat(saved.petCount()).isEqualTo(2);
    assertThat(saved.needsNearbyVet()).isTrue();
  }
}
