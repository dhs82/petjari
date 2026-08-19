package org.example.petjari.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.petjari.model.NearbyFacilityChat;
import org.example.petjari.model.UserSession;
import org.example.petjari.service.NearbyFacilityChatService;
import org.example.petjari.web.WebSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(NearbyFacilityChatApiController.class)
@AutoConfigureMockMvc(addFilters = false)
class NearbyFacilityChatApiControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private NearbyFacilityChatService nearbyFacilityChatService;

  @Test
  @DisplayName("로그인 사용자는 반려생활 주변 시설과 지역 분석을 질문할 수 있다")
  void chat_returnsAiResponse_whenAuthenticated() throws Exception {
    when(nearbyFacilityChatService.chat(any(), any()))
        .thenReturn(
            new NearbyFacilityChat.Response(
                "등록된 동물병원과 산책 공간을 함께 확인해보세요.",
                "gpt-5.5",
                new NearbyFacilityChat.PetNeighborhoodAnalysis(
                    "서울특별시",
                    "강남구",
                    "DOG",
                    "등록된 전용 펫 시설 기준 참고 지표입니다.",
                    List.of(
                        new NearbyFacilityChat.PetNeighborhoodDistrict(
                            "역삼동", 72.5, 2, 1, 1, 3, 2, List.of("동물병원 2곳"), List.of())))));

    mockMvc
        .perform(
            post("/api/nearby-facilities/chat")
                .sessionAttr(
                    WebSupport.LOGIN_USER_KEY,
                    new UserSession("user@example.com", "사용자", List.of("USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "message": "강남역 근처 반려견 생활 인프라를 알려줘",
                      "history": [],
                      "sido": "서울특별시",
                      "sigungu": "강남구",
                      "petType": "DOG"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.answer").value("등록된 동물병원과 산책 공간을 함께 확인해보세요."))
        .andExpect(jsonPath("$.model").value("gpt-5.5"))
        .andExpect(jsonPath("$.analysis.petType").value("DOG"))
        .andExpect(jsonPath("$.analysis.districts[0].dongName").value("역삼동"))
        .andExpect(jsonPath("$.analysis.districts[0].veterinaryCount").value(2));

    verify(nearbyFacilityChatService)
        .chat(any(NearbyFacilityChat.Request.class), any(UserSession.class));
  }

  @Test
  @DisplayName("비로그인 사용자는 주변 시설 챗봇을 사용할 수 없다")
  void chat_returnsUnauthorized_whenAnonymous() throws Exception {
    mockMvc
        .perform(
            post("/api/nearby-facilities/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"질문\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("로그인이 필요한 서비스입니다."));
  }
}
