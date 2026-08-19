package org.example.petjari.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.security.PetjariUserPrincipal;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

public final class WebSupport {
  public static final String LOGIN_USER_KEY = "loginUser";
  public static final String LOGIN_REDIRECT = "redirect:/login";

  private WebSupport() {}

  public static UserSession currentUser(HttpServletRequest req) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      Object principal = authentication.getPrincipal();
      if (principal instanceof PetjariUserPrincipal petjariUserPrincipal) {
        return petjariUserPrincipal.toSession();
      }

      List<String> roles =
          authentication.getAuthorities().stream()
              .map(authority -> authority.getAuthority().replaceFirst("^ROLE_", ""))
              .toList();
      return new UserSession(authentication.getName(), authentication.getName(), roles);
    }

    HttpSession session = req.getSession(false);
    return session == null ? null : (UserSession) session.getAttribute(LOGIN_USER_KEY);
  }

  public static void login(HttpServletRequest req, User user) {
    UserSession session =
        new UserSession(user.getId(), user.getName(), user.getRoles().stream().toList());
    session.setMemberId(user.getMemberId());
    req.getSession().setAttribute(LOGIN_USER_KEY, session);
  }

  public static void logout(HttpServletRequest req) {
    new SecurityContextLogoutHandler()
        .logout(req, null, SecurityContextHolder.getContext().getAuthentication());
  }

  public static boolean isAdmin(User user) {
    return user != null
        && (isAdminRole(user.getRole())
            || (user.getRoles() != null
                && user.getRoles().stream().anyMatch(WebSupport::isAdminRole)));
  }

  public static boolean isAdminRole(String role) {
    if (role == null || role.isBlank()) {
      return false;
    }
    return "ADMIN".equals(role.trim().toUpperCase().replaceFirst("^ROLE_", ""));
  }

  public static void flash(HttpServletRequest req, String type, String message) {
    req.getSession().setAttribute("flash." + type, message);
  }

  public static void prepareView(HttpServletRequest req, String pageTitle, String activePage) {
    req.setAttribute("pageTitle", pageTitle);
    req.setAttribute("activePage", activePage);
  }

  public static String requireLoginRedirect(HttpServletRequest req) {
    if (currentUser(req) == null) {
      flash(req, "error", "로그인이 필요한 서비스입니다.");
      return LOGIN_REDIRECT;
    }
    return null;
  }

  public static String trim(String value) {
    return value == null ? "" : value.trim();
  }

  public static String safe(String value, String defaultValue) {
    return value == null ? defaultValue : value;
  }

  public static int parsePositiveInt(String value, int defaultValue) {
    try {
      int parsed = Integer.parseInt(value);
      return parsed > 0 ? parsed : defaultValue;
    } catch (NumberFormatException | NullPointerException e) {
      return defaultValue;
    }
  }
}
