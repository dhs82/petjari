package org.example.petjari.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {
  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http, ObjectMapper objectMapper, JwtAuthenticationFilter jwtAuthenticationFilter)
      throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exception ->
                exception.authenticationEntryPoint(
                    (request, response, authException) -> {
                      response.setStatus(401);
                      response.setCharacterEncoding("UTF-8");
                      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                      objectMapper.writeValue(
                          response.getWriter(),
                          Map.of(
                              "code", "AUTH_REQUIRED",
                              "message", "로그인이 필요한 서비스입니다."));
                    }))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(
                        HttpMethod.POST,
                        "/api/auth/login",
                        "/api/auth/signup",
                        "/api/auth/find-password")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/auth/oauth/kakao/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/auth/me")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/regions",
                        "/api/sigungu-coords",
                        "/api/deals",
                        "/api/region-deals",
                        "/api/environment",
                        "/api/veterinary-clinics",
                        "/api/walking-spaces",
                        "/api/pet-services",
                        "/api/news")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/notices", "/api/notices/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/reviews")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/reports")
                    .hasRole("ADMIN")
                    .requestMatchers(
                        HttpMethod.GET, "/api/properties/mine", "/api/properties/mine/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/properties/images")
                    .authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/properties")
                    .authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/properties/*/views")
                    .authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/properties/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.DELETE, "/api/properties/**")
                    .authenticated()
                    .requestMatchers("/api/admin/**", "/api/batch/**", "/api/ingest/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET, "/api/me/recent-properties")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/me/recommendations")
                    .authenticated()
                    .requestMatchers("/api/me/pet-profile")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/properties", "/api/properties/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/properties/*/reviews")
                    .authenticated()
                    .requestMatchers(
                        "/api/member/**",
                        "/api/interests/**",
                        "/api/saved-region/**",
                        "/api/favorites/**",
                        "/api/reports/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/notices")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/notices/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/notices/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/**")
                    .permitAll()
                    .anyRequest()
                    .permitAll())
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
      throws Exception {
    return configuration.getAuthenticationManager();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public JwtAuthenticationFilter jwtAuthenticationFilter(
      JwtTokenProvider jwtTokenProvider, UserDetailsService userDetailsService) {
    return new JwtAuthenticationFilter(jwtTokenProvider, userDetailsService);
  }
}
