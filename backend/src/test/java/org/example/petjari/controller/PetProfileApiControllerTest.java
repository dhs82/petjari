package org.example.petjari.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PetProfileApiControllerTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;

  @Test
  void returnsEmptyProfileThenPersistsValidatedHouseholdProfile() throws Exception {
    String accessToken = token(saveUser("pet-profile-api@example.com"));

    mockMvc
        .perform(
            get("/api/me/pet-profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.primaryPetType").doesNotExist())
        .andExpect(jsonPath("$.petSize").doesNotExist())
        .andExpect(jsonPath("$.petCount").value(0));

    mockMvc
        .perform(
            put("/api/me/pet-profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "primaryPetType": "BOTH",
                      "petSize": "MIXED",
                      "petCount": 2,
                      "hasMobilityNeeds": true,
                      "needsQuietHome": true,
                      "needsNearbyVet": true,
                      "needsWalkingSpace": true,
                      "note": "노령견과 고양이"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.primaryPetType").value("BOTH"))
        .andExpect(jsonPath("$.petSize").value("MIXED"))
        .andExpect(jsonPath("$.petCount").value(2))
        .andExpect(jsonPath("$.needsNearbyVet").value(true));
  }

  @Test
  void rejectsUnsupportedTypeSizeAndCount() throws Exception {
    String accessToken = token(saveUser("pet-profile-invalid@example.com"));

    mockMvc
        .perform(
            put("/api/me/pet-profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "primaryPetType": "BIRD",
                      "petSize": "GIANT",
                      "petCount": 0,
                      "hasMobilityNeeds": false,
                      "needsQuietHome": false,
                      "needsNearbyVet": false,
                      "needsWalkingSpace": false
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  private User saveUser(String email) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("펫 프로필 API 테스트");
    user.setPhone("010-1234-5678");
    user.setRole("USER");
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private String token(User user) {
    UserSession session = new UserSession(user.getId(), user.getName(), List.of(user.getRole()));
    session.setMemberId(user.getMemberId());
    return jwtTokenProvider.issue(session).accessToken();
  }
}
