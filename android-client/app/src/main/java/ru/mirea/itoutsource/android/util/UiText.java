package ru.mirea.itoutsource.android.util;

import java.time.*;
import java.time.format.DateTimeFormatter;

public final class UiText {
  private UiText() {}

  public static final String[] STATUSES = {"NEW", "IN_PROGRESS", "WAITING", "RESOLVED", "CLOSED"};
  public static final String[] PRIORITIES = {"LOW", "MEDIUM", "HIGH"};

  public static String status(String s) {
    if (s == null) return "—";
    switch (s) {
      case "NEW":
        return "Новая";
      case "IN_PROGRESS":
        return "В работе";
      case "WAITING":
        return "Ожидает";
      case "RESOLVED":
        return "Решена";
      case "CLOSED":
        return "Закрыта";
      default:
        return s;
    }
  }

  public static String priority(String s) {
    if (s == null) return "—";
    switch (s) {
      case "LOW":
        return "Низкий";
      case "MEDIUM":
        return "Средний";
      case "HIGH":
        return "Высокий";
      case "CRITICAL":
        return "Критический";
      default:
        return s;
    }
  }

  public static String role(String s) {
    if ("ADMIN".equals(s)) return "Администратор";
    if ("EXECUTOR".equals(s)) return "Исполнитель";
    return "Клиент";
  }

  public static String date(String s) {
    if (s == null) return "—";
    try {
      return OffsetDateTime.parse(s)
          .atZoneSameInstant(ZoneId.systemDefault())
          .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
    } catch (java.time.format.DateTimeParseException e) {
      try {
        return LocalDateTime.parse(s).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
      } catch (java.time.format.DateTimeParseException ignored) {
        return s;
      }
    }
  }

  public static String text(Object v) {
    return v == null ? "—" : v.toString();
  }
}
