package org.example.petjari.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.example.petjari.service.AddressGeocodingService;
import org.example.petjari.service.PropertyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PropertyOwnerApiControllerTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;
  @Autowired private PropertyService propertyService;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("일반 회원은 본인 BY_OWNER 매물을 조회·수정·삭제하고 타인 매물은 관리할 수 없다")
  void ownerCanManageOnlyOwnPropertyRegardlessOfRole() throws Exception {
    User owner = saveUser("owner-manage@example.com", "USER");
    User another = saveUser("owner-other@example.com", "USER");
    String ownerToken = token(owner);
    String anotherToken = token(another);

    MvcResult create =
        mockMvc
            .perform(
                post("/api/properties")
                    .queryParam("listingType", "BY_OWNER")
                    .queryParam("requestedConditions", "반려동물 정책 확인 방문")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(propertyBody("집주인 직접 등록 매물")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.propertyId").isNumber())
            .andReturn();
    Number propertyId = JsonPath.read(create.getResponse().getContentAsString(), "$.propertyId");

    mockMvc
        .perform(
            get("/api/properties/mine").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(propertyId.longValue()))
        .andExpect(jsonPath("$[0].listingType").value("BY_OWNER"));

    mockMvc
        .perform(
            put("/api/properties/{id}", propertyId.longValue())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(propertyBody("집주인이 수정한 매물")))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            delete("/api/properties/{id}", propertyId.longValue())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + anotherToken))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            delete("/api/properties/{id}", propertyId.longValue())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("일반 회원은 BY_AGENT 매물을 등록할 수 없다")
  void userCannotCreateAgentListing() throws Exception {
    User user = saveUser("owner-agent-escalation@example.com", "USER");

    mockMvc
        .perform(
            post("/api/properties")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(propertyBody("중개사 매물 권한 시도")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("중개사 또는 관리자만 중개사 매물을 등록할 수 있습니다."));
  }

  @Test
  @DisplayName("비공개 매물의 공개 상세·종속 리소스는 숨기고 소유자 관리 상세는 유지한다")
  void unpublishedPropertyIsHiddenFromEveryPublicResource() throws Exception {
    User owner = saveUser("hidden-owner@example.com", "USER");
    String ownerToken = token(owner);
    MvcResult create =
        mockMvc
            .perform(
                post("/api/properties")
                    .queryParam("listingType", "BY_OWNER")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(propertyBody("검수 중인 비공개 매물")))
            .andExpect(status().isCreated())
            .andReturn();
    long propertyId =
        ((Number) JsonPath.read(create.getResponse().getContentAsString(), "$.propertyId"))
            .longValue();
    propertyService.updateAdminStatus(
        propertyId, new AdminProperty.StatusUpdateRequest("REJECTED", "반려 정책 증빙 부족"));

    mockMvc.perform(get("/api/properties/{id}", propertyId)).andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/properties/{id}/images", propertyId))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/properties/{id}/options", propertyId))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/properties/{id}/registrant", propertyId))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/properties/{id}/reviews", propertyId))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/properties/{id}/pet-fit-score", propertyId))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            get("/api/properties/mine/{id}", propertyId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"));
  }

  @Test
  @DisplayName("단건 점수 재계산은 소유자·관리자만, 전체 재계산은 관리자만 실행한다")
  void petFitRecalculationHonorsOwnershipAndAdminBoundary() throws Exception {
    User owner = saveUser("score-owner@example.com", "USER");
    User outsiderAgent = saveUser("score-outsider-agent@example.com", "AGENT");
    User admin = saveUser("score-admin@example.com", "ADMIN");
    String ownerToken = token(owner);
    MvcResult create =
        mockMvc
            .perform(
                post("/api/properties")
                    .queryParam("listingType", "BY_OWNER")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(propertyBody("점수 재계산 권한 매물")))
            .andExpect(status().isCreated())
            .andReturn();
    long propertyId =
        ((Number) JsonPath.read(create.getResponse().getContentAsString(), "$.propertyId"))
            .longValue();

    mockMvc
        .perform(
            post("/api/properties/{id}/pet-fit-score/recalculate", propertyId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(outsiderAgent)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("매물 소유자 또는 관리자만 점수를 재계산할 수 있습니다."));
    mockMvc
        .perform(
            post("/api/properties/{id}/pet-fit-score/recalculate", propertyId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            post("/api/pet-fit-score/recalculate-all")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(outsiderAgent)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("관리자만 전체 점수를 재계산할 수 있습니다."));
    mockMvc
        .perform(
            post("/api/pet-fit-score/recalculate-all")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.count").isNumber());
  }

  private User saveUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("집주인 테스트");
    user.setPhone("010-5555-6666");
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

  private String propertyBody(String title) {
    return """
           {
             "region": {
               "sidoCode": "11",
               "sidoName": "서울특별시",
               "sigunguCode": "11110",
               "sigunguName": "종로구",
               "dongCode": "11110101",
               "dongName": "청운동"
             },
             "title": "%s",
             "description": "반려동물 동반 입주 조건을 확인한 집주인 직접 매물입니다.",
             "propertyType": "VILLA",
             "tradeType": "JEONSE",
             "sold": false,
             "address": "서울특별시 종로구 청운동 20",
             "addressDetail": "201호",
             "latitude": 37.5842,
             "longitude": 126.9681,
             "depositAmount": 220000000,
             "monthlyRent": null,
             "saleAmount": null,
             "maintenanceFee": 80000,
             "areaM2": 54.3,
             "floor": 2,
             "totalFloors": 4,
             "roomCount": 2,
             "bathroomCount": 1,
             "availableFrom": "2026-09-01",
             "images": [],
             "petPolicy": {
               "petAllowed": true,
               "allowedPetTypes": ["DOG", "CAT"],
               "maxPetSize": "MEDIUM",
               "maxPetCount": 2,
               "extraDeposit": 500000,
               "hasElevator": false,
               "hasSafetyGate": true,
               "hasNonSlipFloor": true,
               "hasBalconySafety": true,
               "hasPetWashStation": false,
               "hasSoundproofing": true,
               "note": "공용부 리드줄 필수"
             },
             "options": []
           }
           """
        .formatted(title);
  }
}
