package org.example.petjari.model;

public final class AdminUser {

  private AdminUser() {}

  public record Summary(
      long memberId,
      String email,
      String name,
      String phone,
      String role,
      String status,
      long activePropertyCount,
      long pendingPropertyCount,
      long rejectedPropertyCount,
      String createdAt,
      String lastLoginAt) {}

  public record RoleUpdateRequest(String role) {}
}
