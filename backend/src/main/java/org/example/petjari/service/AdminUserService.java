package org.example.petjari.service;

import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminUser;
import org.example.petjari.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AdminUserService {

  private static final Set<String> USER_ROLES = Set.of("USER", "AGENT", "ADMIN");

  private final UserRepository userRepository;
  private final AccountDeletionService accountDeletionService;

  @Transactional(readOnly = true)
  public List<AdminUser.Summary> findUsers(String role) {
    return userRepository.findAdminUsers(normalizeOptionalRole(role));
  }

  @Transactional
  public void updateRole(
      long adminMemberId, long targetMemberId, AdminUser.RoleUpdateRequest request) {
    if (adminMemberId == targetMemberId) {
      throw new IllegalArgumentException("본인 권한은 관리자 화면에서 변경할 수 없습니다.");
    }
    if (request == null) {
      throw new IllegalArgumentException("변경할 권한을 입력해주세요.");
    }

    int updated =
        userRepository.updateRoleByMemberId(targetMemberId, normalizeRequiredRole(request.role()));
    if (updated == 0) {
      throw new IllegalArgumentException("권한을 변경할 회원을 찾을 수 없습니다.");
    }
  }

  @Transactional
  public void forceDelete(long adminMemberId, long targetMemberId) {
    if (adminMemberId == targetMemberId) {
      throw new IllegalArgumentException("본인 계정은 강제 삭제할 수 없습니다.");
    }

    accountDeletionService.withdraw(targetMemberId);
  }

  private String normalizeOptionalRole(String role) {
    if (!StringUtils.hasText(role)) {
      return null;
    }
    return normalizeRequiredRole(role);
  }

  private String normalizeRequiredRole(String role) {
    String normalized = StringUtils.hasText(role) ? role.trim().toUpperCase() : "";
    if (!USER_ROLES.contains(normalized)) {
      throw new IllegalArgumentException("지원하지 않는 회원 권한입니다.");
    }
    return normalized;
  }
}
