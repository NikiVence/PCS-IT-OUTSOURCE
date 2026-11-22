package ru.mirea.project.backend.service;

import static org.springframework.http.HttpStatus.*;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.dto.AccountResponse;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.security.*;

@Service
public class LoginSessions {
  private final UserAccountRepository users;
  private final PasswordEncoder encoder;
  private final TokenService tokens;
  private final SessionService sessions;
  private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();
  private final AuthService authentication;

  private record Attempt(int count, Instant until) {}

  public record Tokens(
      String accessToken,
      String refreshToken,
      String tokenType,
      int expiresIn,
      AccountResponse user) {}

  public LoginSessions(
      UserAccountRepository users,
      PasswordEncoder encoder,
      TokenService tokens,
      SessionService sessions, AuthService authentication) {
    this.users = users;
    this.encoder = encoder;
    this.tokens = tokens;
    this.sessions = sessions;
    this.authentication = authentication;
  }

  public Tokens login(String username, String password, String remoteAddress) {
    if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
      throw new ResponseStatusException(BAD_REQUEST, "Пароль превышает 72 байта UTF-8");
    }
    Instant now = Instant.now();
    attempts.entrySet().removeIf(e -> e.getValue().until().isBefore(now));
    String key = remoteAddress;
    Attempt attempt = attempts.get(key);
    if (attempt != null && attempt.count() >= 10)
      throw new ResponseStatusException(
          TOO_MANY_REQUESTS, "Слишком много попыток. Подождите 5 минут");
    var user = authentication.authenticate(username,password);
    if (user == null) {
      attempts.compute(
          key,
          (k, v) ->
              new Attempt(
                  v == null ? 1 : v.count() + 1, v == null ? now.plusSeconds(300) : v.until()));
      throw new ResponseStatusException(UNAUTHORIZED, "Неверный логин или пароль");
    }
    attempts.remove(key);
    return issue(user);
  }

  @Transactional
  public Tokens refresh(String token) {
    var session = sessions.consume(token);
    var user =
        users
            .findById(((Number) session.get("user_id")).intValue())
            .filter(u -> u.isActive())
            .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Учётка недоступна"));
    return issue(user);
  }

  @Transactional
  public Tokens changePassword(String username, String currentPassword, String newPassword) {
    var user = users.findByUsername(username).orElseThrow();
    if (!encoder.matches(currentPassword, user.getPasswordHash()))
      throw new ResponseStatusException(BAD_REQUEST, "Текущий пароль неверен");
    PasswordPolicy.validate(newPassword);
    if (encoder.matches(newPassword, user.getPasswordHash()))
      throw new ResponseStatusException(BAD_REQUEST, "Новый пароль должен отличаться");
    user.setPasswordHash(encoder.encode(newPassword));
    user.setMustChangePassword(false);
    users.save(user);
    sessions.revokeAll(user.getId());
    return issue(user);
  }

  public Tokens issue(ru.mirea.project.backend.domain.UserAccount user) {
    var session = sessions.create(user.getId());
    return new Tokens(
        tokens.issue(user, session.id()),
        session.refreshToken(),
        "Bearer",
        900,
        AccountResponse.from(user));
  }
}
