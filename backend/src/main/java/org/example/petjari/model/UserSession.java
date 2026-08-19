package org.example.petjari.model;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserSession {
  private String id;
  private String name;
  private List<String> roles = new ArrayList<>();
  private Long memberId;

  public UserSession(String id, String name) {
    this(id, name, List.of("USER"));
  }

  public UserSession(String id, String name, List<String> roles) {
    this.id = id;
    this.name = name;
    this.roles = roles;
  }

  public String getEmail() {
    return id;
  }

  public String getRole() {
    return roles == null || roles.isEmpty() ? "USER" : roles.get(0);
  }
}
