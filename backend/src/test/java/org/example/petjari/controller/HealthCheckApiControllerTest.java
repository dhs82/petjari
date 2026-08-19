package org.example.petjari.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.example.petjari.web.WebMvcConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthCheckApiController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(WebMvcConfig.class)
@TestPropertySource(properties = "petjari.web.cors.allowed-origins=https://petjari.example.com/")
class HealthCheckApiControllerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  @DisplayName("Health check API returns backend status")
  void health_returnsBackendStatus() throws Exception {
    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.service").value("petjari-backend"));
  }

  @Test
  @DisplayName("CORS allows configured frontend origin")
  void cors_allowsConfiguredFrontendOrigin() throws Exception {
    mockMvc
        .perform(
            options("/api/health")
                .header("Origin", "https://petjari.example.com")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "https://petjari.example.com"));
  }
}
