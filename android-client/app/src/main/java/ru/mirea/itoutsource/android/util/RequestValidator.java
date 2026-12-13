package ru.mirea.itoutsource.android.util;

import java.math.BigDecimal;
import java.util.*;

public final class RequestValidator {
  private RequestValidator() {}

  public static String error(
      String title, String description, Long category, String number, String rating, String tags) {
    if (title == null || title.trim().length() < 3 || title.trim().length() > 150)
      return "Название: от 3 до 150 символов";
    if (description == null || description.trim().isEmpty()) return "Заполните описание";
    if (category == null) return "Выберите категорию";
    try {
      if (number != null && !number.trim().isEmpty()) {
        BigDecimal n = new BigDecimal(number.trim());
        if (Math.max(0, n.precision() - n.scale()) > 10 || Math.max(0, n.scale()) > 2)
          return "Число: до 10 цифр до запятой и 2 после (разделитель — точка)";
      }
    } catch (NumberFormatException e) {
      return "Введите корректное число, например 125.50";
    }
    try {
      if (rating != null && !rating.trim().isEmpty()) {
        int v = Integer.parseInt(rating.trim());
        if (v < 1 || v > 5) return "Оценка: от 1 до 5";
      }
    } catch (NumberFormatException e) {
      return "Оценка должна быть целым числом от 1 до 5";
    }
    Set<String> set = tags(tags);
    if (set.size() > 50) return "Не более 50 тегов";
    for (String t : set) if (t.length() > 100) return "Каждый тег — не более 100 символов";
    return null;
  }

  public static Set<String> tags(String value) {
    Set<String> result = new LinkedHashSet<>();
    if (value != null)
      for (String t : value.split("[,;]")) if (!t.trim().isEmpty()) result.add(t.trim());
    return result;
  }
}
