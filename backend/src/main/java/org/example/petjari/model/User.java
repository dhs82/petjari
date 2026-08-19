package org.example.petjari.model;

import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class User {
  private Long memberId;
  private String id;
  private String passwordHash;
  private String name;
  private String address;
  private String phone;
  private String role = "USER";
  private String status = "ACTIVE";
  private Set<String> roles = new LinkedHashSet<>(Set.of("USER"));

  public User(String id, String passwordHash, String name, String address, String phone) {
    this(id, passwordHash, name, address, phone, Set.of("USER"));
  }

  public User(
      String id,
      String passwordHash,
      String name,
      String address,
      String phone,
      Set<String> roles) {
    this.id = id;
    this.passwordHash = passwordHash;
    this.name = name;
    this.address = address;
    this.phone = phone;
    setRoles(roles);
  }

  public void setRoles(Set<String> roles) {
    this.roles =
        roles == null || roles.isEmpty()
            ? new LinkedHashSet<>(Set.of("USER"))
            : new LinkedHashSet<>(roles);
    this.role = this.roles.iterator().next();
  }

  public String getEmail() {
    return id;
  }

  public void setEmail(String email) {
    this.id = email;
  }

  public void setRole(String role) {
    this.role = role == null || role.isBlank() ? "USER" : role;
    this.roles = new LinkedHashSet<>(Set.of(this.role));
  }
}
