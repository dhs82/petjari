package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.AdminUser;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
class AdminUserServiceTest {

  @Autowired private AdminUserService adminUserService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  @Test
  @DisplayName("관리자는 회원 권한을 바꾸고 회원을 강제 삭제할 수 있다")
  void adminUpdatesRoleAndForceDeletesUser() {
    User admin = saveUser("admin-user-service@example.com", "관리자", "ADMIN");
    User target = saveUser("target-user-service@example.com", "대상 회원", "USER");

    adminUserService.updateRole(
        admin.getMemberId(), target.getMemberId(), new AdminUser.RoleUpdateRequest("AGENT"));
    assertThat(adminUserService.findUsers("AGENT"))
        .anySatisfy(
            summary -> {
              assertThat(summary.memberId()).isEqualTo(target.getMemberId());
              assertThat(summary.role()).isEqualTo("AGENT");
            });

    adminUserService.forceDelete(admin.getMemberId(), target.getMemberId());
    assertThat(adminUserService.findUsers(null))
        .noneMatch(summary -> summary.memberId() == target.getMemberId());
  }

  @Test
  @DisplayName("관리자는 본인 권한 변경과 본인 강제 삭제를 할 수 없다")
  void adminCannotMutateSelf() {
    User admin = saveUser("self-admin-user-service@example.com", "본인 관리자", "ADMIN");

    assertThatThrownBy(
            () ->
                adminUserService.updateRole(
                    admin.getMemberId(),
                    admin.getMemberId(),
                    new AdminUser.RoleUpdateRequest("USER")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("본인 권한은 관리자 화면에서 변경할 수 없습니다.");

    assertThatThrownBy(() -> adminUserService.forceDelete(admin.getMemberId(), admin.getMemberId()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("본인 계정은 강제 삭제할 수 없습니다.");
  }

  @Test
  @DisplayName("중개사 관리 목록은 상태별 등록 매물 개수를 제공한다")
  void countsAgentPropertiesByStatus() {
    User agent = saveUser("agent-count-target@example.com", "카운트 중개사", "AGENT");

    propertyService.create(agent.getMemberId(), request("게시 매물"));
    long pendingId = propertyService.create(agent.getMemberId(), request("보류 매물"));
    long rejectedId = propertyService.create(agent.getMemberId(), request("거절 매물"));
    propertyService.updateAdminStatus(
        pendingId, new AdminProperty.StatusUpdateRequest("PENDING", null));
    propertyService.updateAdminStatus(
        rejectedId, new AdminProperty.StatusUpdateRequest("REJECTED", "검수 반려"));

    AdminUser.Summary summary =
        adminUserService.findUsers("AGENT").stream()
            .filter(user -> user.memberId() == agent.getMemberId())
            .findFirst()
            .orElseThrow();

    assertThat(summary.activePropertyCount()).isEqualTo(1);
    assertThat(summary.pendingPropertyCount()).isEqualTo(1);
    assertThat(summary.rejectedPropertyCount()).isEqualTo(1);
  }

  private User saveUser(String email, String name, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName(name);
    user.setPhone("010-1000-2000");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request request(String title) {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection("11", "서울특별시", "11110", "종로구", "11110101", "청운동"),
        title,
        "중개사 상태별 카운트 테스트 매물입니다.",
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
        List.of(),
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
            "현관 안전문 포함"));
  }
}
