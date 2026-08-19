package org.example.petjari.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.PropertyService;
import org.example.petjari.web.WebSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminPropertyApiController.class)
@AutoConfigureMockMvc(addFilters = false)
class AdminPropertyApiControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private PropertyService propertyService;

  @MockitoBean private UserRepository userRepository;

  @Test
  @DisplayName("관리자는 PUT 요청으로 매물을 반려 처리할 수 있다")
  void replaceStatus_rejectsProperty_whenAdmin() throws Exception {
    User admin = new User();
    admin.setEmail("admin@example.com");
    admin.setName("관리자");
    admin.setRole("ADMIN");
    admin.setStatus("ACTIVE");
    when(userRepository.findById("admin@example.com")).thenReturn(Optional.of(admin));

    mockMvc
        .perform(
            put("/api/admin/properties/{id}/status", 7L)
                .sessionAttr(
                    WebSupport.LOGIN_USER_KEY,
                    new UserSession("admin@example.com", "관리자", List.of("ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "status": "REJECTED",
                      "rejectionReason": "사진 정보가 부족합니다."
                    }
                    """))
        .andExpect(status().isOk());

    verify(propertyService)
        .updateAdminStatus(7L, new AdminProperty.StatusUpdateRequest("REJECTED", "사진 정보가 부족합니다."));
  }
}
