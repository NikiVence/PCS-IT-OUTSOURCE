package ru.mirea.project.backend.security;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SessionService {
  private final JdbcTemplate jdbc;
  private final SecureRandom random = new SecureRandom();

  public SessionService(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public record Session(String id, String refreshToken) {}

  public Session create(int userId) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    String id = UUID.randomUUID().toString();
    jdbc.update(
        "INSERT INTO refresh_sessions(id,user_id,token_hash,expires_at) VALUES (?::uuid,?,?,?)",
        id,
        userId,
        hash(token),
        Timestamp.from(Instant.now().plus(14, ChronoUnit.DAYS)));
    return new Session(id, token);
  }

  @Transactional
  public Map<String, Object> consume(String token) {
    if (token == null || token.length() > 200)
      throw new ResponseStatusException(UNAUTHORIZED, "Сессия недействительна");
    var rows =
        jdbc.queryForList(
            "UPDATE refresh_sessions SET revoked=true WHERE token_hash=? AND NOT revoked AND"
                + " expires_at>now() RETURNING user_id,id",
            hash(token));
    if (rows.isEmpty())
      throw new ResponseStatusException(UNAUTHORIZED, "Сессия истекла или отозвана");
    return rows.getFirst();
  }

  public boolean active(String id, int userId) {
    if (id == null) return false;
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM refresh_sessions WHERE id::text=? AND user_id=? AND NOT"
                + " revoked AND expires_at>now())",
            Boolean.class,
            id,
            userId));
  }

  public void revoke(String id) {
    jdbc.update("UPDATE refresh_sessions SET revoked=true WHERE id::text=?", id);
  }

  public void revokeAll(int userId) {
    jdbc.update("UPDATE refresh_sessions SET revoked=true WHERE user_id=?", userId);
  }

  private String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
