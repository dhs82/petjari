package org.example.petjari.security;

import java.util.Collection;
import java.util.List;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class PetjariUserPrincipal implements UserDetails {
  private final User user;
  private final List<GrantedAuthority> authorities;

  public PetjariUserPrincipal(User user) {
    this.user = user;
    this.authorities =
        user.getRoles().stream()
            .map(PetjariUserPrincipal::roleAuthority)
            .map(SimpleGrantedAuthority::new)
            .map(GrantedAuthority.class::cast)
            .toList();
  }

  public String getId() {
    return user.getId();
  }

  public String getDisplayName() {
    return user.getName();
  }

  public Long getMemberId() {
    return user.getMemberId();
  }

  public UserSession toSession() {
    UserSession session =
        new UserSession(user.getId(), user.getName(), user.getRoles().stream().toList());
    session.setMemberId(user.getMemberId());
    return session;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }

  @Override
  public String getPassword() {
    return user.getPasswordHash();
  }

  @Override
  public String getUsername() {
    return user.getId();
  }

  @Override
  public boolean isEnabled() {
    return "ACTIVE".equalsIgnoreCase(user.getStatus());
  }

  private static String roleAuthority(String role) {
    return role.startsWith("ROLE_") ? role : "ROLE_" + role;
  }
}
