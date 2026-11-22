package ru.mirea.project.backend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.security.AccountAccessFilter;
import ru.mirea.project.backend.security.SessionService;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
  @Bean
  SecurityFilterChain security(
      HttpSecurity http,
      UserAccountRepository users,
      SessionService sessions,
      ObjectMapper json,
      org.springframework.jdbc.core.JdbcTemplate jdbc)
      throws Exception {
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/",
                        "/index.html",
                        "/app.js",
                        "/style.css",
                        "/favicon.ico",
                        "/actuator/health",
                        "/error",
                        "/api-docs.html",
                        "/swagger-ui/**",
                        "/swagger-ui.html")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh")
                    .permitAll()
                    .requestMatchers("/api/admin/**", "/v3/api-docs/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET, "/api/categories/**")
                    .authenticated()
                    .requestMatchers("/api/categories/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/requests/import/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            o ->
                o.jwt(jwt -> {})
                    .authenticationEntryPoint(
                        (req, res, e) -> {
                          res.setStatus(401);
                          res.setContentType("application/json;charset=UTF-8");
                          json.writeValue(
                              res.getOutputStream(),
                              Map.of(
                                  "status",
                                  401,
                                  "error",
                                  "Unauthorized",
                                  "message",
                                  "Требуется вход"));
                        }))
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(
                        (req, res, ex) -> {
                          res.setStatus(401);
                          res.setContentType("application/json;charset=UTF-8");
                          json.writeValue(
                              res.getOutputStream(),
                              Map.of(
                                  "status",
                                  401,
                                  "error",
                                  "Unauthorized",
                                  "message",
                                  "Требуется вход"));
                        })
                    .accessDeniedHandler(
                        (req, res, ex) -> {
                          res.setStatus(403);
                          res.setContentType("application/json;charset=UTF-8");
                          json.writeValue(
                              res.getOutputStream(),
                              Map.of(
                                  "status",
                                  403,
                                  "error",
                                  "Forbidden",
                                  "message",
                                  "Недостаточно прав"));
                        }))
        .addFilterAfter(new AuditFilter(jdbc), BearerTokenAuthenticationFilter.class)
        .addFilterAfter(new AccountAccessFilter(users, sessions, json), AuditFilter.class);
    return http.build();
  }
}
