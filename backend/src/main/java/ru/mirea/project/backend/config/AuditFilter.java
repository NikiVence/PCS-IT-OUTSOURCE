package ru.mirea.project.backend.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class AuditFilter extends OncePerRequestFilter {
  private final JdbcTemplate jdbc;

  public AuditFilter(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String id = request.getHeader("X-Correlation-ID");
    if (id == null || !id.matches("[a-zA-Z0-9-]{1,80}")) id = UUID.randomUUID().toString();
    response.setHeader("X-Correlation-ID", id);
    MDC.put("correlationId", id);
    try {
      chain.doFilter(request, response);
      if (!request.getMethod().equals("GET") && request.getRequestURI().startsWith("/api/")) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String user =
            auth == null || auth instanceof AnonymousAuthenticationToken ? null : auth.getName();
        if (user == null && request.getAttribute("auditUser") instanceof String name) user = name;
        String path = request.getRequestURI();
        String entity =
            path.startsWith("/api/requests")
                ? "REQUEST"
                : path.startsWith("/api/admin/users") ? "USER" : "AUTH";
        String event =
            path.equals("/api/auth/login")
                ? (response.getStatus() < 400 ? "LOGIN" : "LOGIN_FAILED")
                : request.getMethod();
        UUID uuid = null;
        for (String part : path.split("/")) {
          if (part.matches(
              "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            uuid = UUID.fromString(part);
            break;
          }
        }
        String description = request.getMethod() + " " + path + " → " + response.getStatus();
        jdbc.update(
            "INSERT INTO"
                + " audit_events(username,event_type,entity_type,entity_id,description,correlation_id)"
                + " VALUES (?,?,?,?,?,?)",
            user,
            event,
            entity,
            uuid,
            description.substring(0, Math.min(500, description.length())),
            id);
      }
    } finally {
      MDC.remove("correlationId");
    }
  }
}
