package ru.mirea.project.backend.security;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PasswordPolicy {
  private PasswordPolicy() {}

  public static void validate(String value) {
    if (value == null
        || value.length() < 12
        || value.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Пароль должен содержать минимум 12 символов и не более 72 байт UTF-8");
    }
  }
}
