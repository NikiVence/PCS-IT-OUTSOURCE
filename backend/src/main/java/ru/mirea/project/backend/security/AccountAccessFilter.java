package ru.mirea.project.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mirea.project.backend.repository.UserAccountRepository;

public class AccountAccessFilter extends OncePerRequestFilter {
  private final UserAccountRepository users;
  private final SessionService sessions;
  private final ObjectMapper json;

  public AccountAccessFilter(
      UserAccountRepository users, SessionService sessions, ObjectMapper json) {
    this.users = users;
    this.sessions = sessions;
    this.json = json;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (SecurityContextHolder.getContext().getAuthentication()
        instanceof JwtAuthenticationToken auth) {
      var account = users.findByUsername(auth.getName()).orElse(null);
      if (account == null
          || !account.isActive()
          || !sessions.active(auth.getToken().getClaimAsString("sid"), account.getId())) {
        SecurityContextHolder.clearContext();
        fail(response, 401, "Учётка отключена или сессия завершена");
        return;
      }
      SecurityContextHolder.getContext()
          .setAuthentication(
              new JwtAuthenticationToken(
                  auth.getToken(),
                  List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole().name()))));
      String path = request.getRequestURI();
      if (account.isMustChangePassword()
          && !List.of("/api/auth/me", "/api/auth/change-password", "/api/auth/logout")
              .contains(path)) {
        fail(response, 403, "Сначала смените временный пароль");
        return;
      }
    }
    chain.doFilter(request, response);
  }

  private void fail(HttpServletResponse response, int status, String message) throws IOException {
    response.setStatus(status);
    response.setContentType("application/json;charset=UTF-8");
    json.writeValue(
        response.getOutputStream(),
        Map.of(
            "status",
            status,
            "error",
            status == 401 ? "Unauthorized" : "Forbidden",
            "message",
            message));
  }
}
