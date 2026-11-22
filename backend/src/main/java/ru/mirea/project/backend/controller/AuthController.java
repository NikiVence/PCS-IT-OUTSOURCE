package ru.mirea.project.backend.controller;

import static org.springframework.http.HttpStatus.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import ru.mirea.project.backend.dto.*;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.security.*;
import ru.mirea.project.backend.service.LoginSessions;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final LoginSessions login;
  private final UserAccountRepository users;
  private final SessionService sessions;

  public AuthController(LoginSessions login, UserAccountRepository users, SessionService sessions) {
    this.login = login;
    this.users = users;
    this.sessions = sessions;
  }

  public record Refresh(@NotBlank String refreshToken) {}

  public record PasswordChange(@NotBlank String currentPassword, @NotBlank String newPassword) {}

  @PostMapping("/login")
  public LoginSessions.Tokens login(
      @Valid @RequestBody LoginRequest input, HttpServletRequest request) {
    var result = login.login(input.username(), input.password(), request.getRemoteAddr());
    request.setAttribute("auditUser", result.user().username());
    return result;
  }

  @PostMapping("/refresh")
  public LoginSessions.Tokens refresh(@Valid @RequestBody Refresh input) {
    return login.refresh(input.refreshToken());
  }

  @GetMapping("/me")
  public AccountResponse me(Principal principal) {
    return AccountResponse.from(users.findByUsername(principal.getName()).orElseThrow());
  }

  @PostMapping("/logout")
  public void logout(JwtAuthenticationToken auth) {
    sessions.revoke(auth.getToken().getClaimAsString("sid"));
  }

  @PostMapping("/change-password")
  public LoginSessions.Tokens changePassword(
      @Valid @RequestBody PasswordChange input, Principal principal) {
    return login.changePassword(principal.getName(), input.currentPassword(), input.newPassword());
  }
}
