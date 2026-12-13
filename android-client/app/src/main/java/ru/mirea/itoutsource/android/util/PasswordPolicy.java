package ru.mirea.itoutsource.android.util;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
  private PasswordPolicy() {}

  public static String error(String value) {
    if (value == null || value.length() < 12) return "Пароль должен содержать минимум 12 символов";
    if (value.getBytes(StandardCharsets.UTF_8).length > 72)
      return "Пароль не должен превышать 72 байта UTF-8 (ограничение BCrypt)";
    return null;
  }
}
