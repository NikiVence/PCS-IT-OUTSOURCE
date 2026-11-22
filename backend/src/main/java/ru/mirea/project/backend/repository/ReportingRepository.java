package ru.mirea.project.backend.repository;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class ReportingRepository {
  private final JdbcTemplate jdbc;

  public ReportingRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Map<String, Object> summary() {
    Map<String, Object> result =
        new LinkedHashMap<>(
            jdbc.queryForMap(
                "SELECT count(*) AS total, count(*) FILTER (WHERE NOT archived) AS active, count(*)"
                    + " FILTER (WHERE archived) AS archived, count(*) FILTER (WHERE"
                    + " boolean_indicator IS TRUE) AS flagged, coalesce(avg(numeric_indicator),0)"
                    + " AS average FROM requests"));
    result.put(
        "byCategory",
        jdbc.queryForList(
            "SELECT c.name AS label,count(*) AS count FROM requests r JOIN request_categories c ON"
                + " c.id=r.category_id GROUP BY c.name ORDER BY c.name"));
    result.put(
        "byStatus",
        jdbc.queryForList(
            "SELECT status AS label,count(*) AS count FROM requests GROUP BY status ORDER BY"
                + " status"));
    result.put(
        "byComputedIndicator",
        jdbc.queryForList(
            "SELECT computed_indicator AS label,count(*) AS count FROM requests GROUP BY"
                + " computed_indicator ORDER BY computed_indicator"));
    return result;
  }

  public Map<String, Object> audit(
      String search, int page, int size, String sortBy, String direction) {
    String field =
        switch (sortBy) {
          case "created_at" -> "created_at";
          case "username" -> "username";
          case "event_type" -> "event_type";
          default -> throw new ResponseStatusException(BAD_REQUEST, "Недопустимое поле сортировки");
        };
    String order =
        switch (direction) {
          case "ASC" -> "ASC";
          case "DESC" -> "DESC";
          default ->
              throw new ResponseStatusException(BAD_REQUEST, "Недопустимое направление сортировки");
        };
    int limit = Math.max(1, Math.min(100, size));
    String query = "%" + search + "%";
    String where = " WHERE description ILIKE ? OR username ILIKE ? OR event_type ILIKE ?";
    return Map.of(
        "content",
        jdbc.queryForList(
            "SELECT * FROM audit_events"
                + where
                + " ORDER BY "
                + field
                + " "
                + order
                + ",id DESC LIMIT ? OFFSET ?",
            query,
            query,
            query,
            limit,
            (long) Math.max(page, 0) * limit),
        "totalElements",
        Objects.requireNonNull(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_events" + where, Long.class, query, query, query)));
  }
}
