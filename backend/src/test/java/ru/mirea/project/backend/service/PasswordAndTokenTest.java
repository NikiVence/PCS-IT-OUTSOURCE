package ru.mirea.project.backend.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.security.PasswordPolicy;
import ru.mirea.project.backend.security.TokenService;

class PasswordAndTokenTest {
  @Test
  void rejectsShortAndMultibytePasswordsBeyondBcryptLimit() {
    assertThrows(ResponseStatusException.class, () -> PasswordPolicy.validate("short"));
    assertThrows(ResponseStatusException.class, () -> PasswordPolicy.validate("я".repeat(37)));
    assertDoesNotThrow(() -> PasswordPolicy.validate("long-enough-password"));
  }

  @Test
  void issuesSignedJwtWithExpiryAndSessionAndRejectsWrongKey() {
    String secret = Base64.getEncoder().encodeToString(new byte[32]);
    var service = new TokenService(secret, "it-outsource");
    var user = UserAccount.createAdmin("admin", "Admin", "admin@example.test", "hash");
    String token = service.issue(user, "test-session");
    var jwt = service.jwtDecoder().decode(token);
    assertEquals("admin", jwt.getSubject());
    assertEquals("ADMIN", jwt.getClaimAsString("role"));
    assertEquals("test-session", jwt.getClaimAsString("sid"));
    assertEquals(900, jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond());
    byte[] otherKey = new byte[32];
    otherKey[0] = 1;
    var otherService =
        new TokenService(Base64.getEncoder().encodeToString(otherKey), "it-outsource");
    assertThrows(JwtException.class, () -> otherService.jwtDecoder().decode(token));
  }
}
