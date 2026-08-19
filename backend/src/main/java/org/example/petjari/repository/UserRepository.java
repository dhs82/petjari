package org.example.petjari.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.mapper.UserMapper;
import org.example.petjari.model.AdminUser;
import org.example.petjari.model.User;
import org.example.petjari.repository.support.RowMap;
import org.example.petjari.security.oauth.KakaoOAuthUserProfile;
import org.example.petjari.util.EmailIdentityHash;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

  private final UserMapper mapper;

  public UserRepository(UserMapper mapper) {
    this.mapper = mapper;
  }

  public boolean existsById(String id) {
    // 탈퇴 시 email 원문은 지우되 불변 해시를 유지해 같은 이메일의 재가입 경쟁까지 차단한다.
    return mapper.countByEmail(id, EmailIdentityHash.sha256(id)) > 0;
  }

  public void save(User user) {
    mapper.save(userParams(user));
  }

  public Optional<User> findById(String id) {
    return mapper.findByEmail(id).stream().map(this::toUser).findFirst();
  }

  public Optional<User> findBySocialAccount(String provider, String providerUserId) {
    return mapper.findBySocialAccount(provider, providerUserId).stream()
        .map(this::toUser)
        .findFirst();
  }

  public boolean socialAccountExists(String provider, String providerUserId) {
    return mapper.countSocialAccount(provider, providerUserId) > 0;
  }

  public void linkSocialAccount(long memberId, KakaoOAuthUserProfile profile) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("memberId", memberId);
    params.put("provider", profile.provider());
    params.put("providerUserId", profile.providerUserId());
    params.put("email", profile.email());
    mapper.saveSocialAccount(params);
  }

  public List<AdminUser.Summary> findAdminUsers(String role) {
    String normalizedRole = role == null || role.isBlank() ? null : role.trim().toUpperCase();
    return mapper.findAdminUsers(normalizedRole).stream().map(this::toAdminSummary).toList();
  }

  public void update(User user, boolean passwordChanged) {
    Map<String, Object> params = userParams(user);
    params.put("passwordChanged", passwordChanged);
    mapper.update(params);
  }

  public int updateRoleByMemberId(long memberId, String role) {
    return mapper.updateRoleByMemberId(memberId, role);
  }

  public Optional<String> findNonDeletedEmailByMemberIdForUpdate(long memberId) {
    return mapper.findNonDeletedEmailByMemberIdForUpdate(memberId).stream().findFirst();
  }

  public Optional<String> findActiveEmailByMemberIdForUpdate(long memberId) {
    return mapper.findActiveEmailByMemberIdForUpdate(memberId).stream().findFirst();
  }

  public int anonymizeAndSoftDeleteByMemberId(long memberId) {
    return mapper.anonymizeAndSoftDeleteByMemberId(memberId);
  }

  public void clearSocialAccountEmailByMemberId(long memberId) {
    mapper.clearSocialAccountEmailByMemberId(memberId);
  }

  public void anonymizeAgentProfileByMemberId(long memberId) {
    mapper.anonymizeAgentProfileByMemberId(memberId);
  }

  public void touchLastLogin(String id) {
    mapper.touchLastLogin(id);
  }

  private Map<String, Object> userParams(User user) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("email", user.getId());
    params.put("identityEmailHash", EmailIdentityHash.sha256(user.getId()));
    params.put("passwordHash", user.getPasswordHash());
    params.put("name", user.getName());
    params.put("phone", user.getPhone());
    params.put("role", user.getRole());
    params.put("status", user.getStatus());
    return params;
  }

  private User toUser(Map<String, Object> row) {
    User user = new User();
    user.setMemberId(RowMap.longValue(row, "id"));
    user.setId(RowMap.string(row, "email"));
    user.setPasswordHash(RowMap.string(row, "password_hash"));
    user.setName(RowMap.string(row, "name"));
    user.setPhone(RowMap.string(row, "phone"));
    user.setRole(RowMap.string(row, "role"));
    user.setStatus(RowMap.string(row, "status"));
    return user;
  }

  private AdminUser.Summary toAdminSummary(Map<String, Object> row) {
    return new AdminUser.Summary(
        RowMap.longValue(row, "id"),
        RowMap.string(row, "email"),
        RowMap.string(row, "name"),
        RowMap.string(row, "phone"),
        RowMap.string(row, "role"),
        RowMap.string(row, "status"),
        RowMap.longValue(row, "active_property_count"),
        RowMap.longValue(row, "pending_property_count"),
        RowMap.longValue(row, "rejected_property_count"),
        RowMap.timestampString(row, "created_at"),
        RowMap.timestampString(row, "last_login_at"));
  }
}
