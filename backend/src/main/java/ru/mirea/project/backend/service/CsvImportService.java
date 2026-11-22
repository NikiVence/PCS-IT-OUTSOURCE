package ru.mirea.project.backend.service;

import static org.springframework.http.HttpStatus.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.*;
import ru.mirea.project.backend.repository.*;

@Service
public class CsvImportService {
  private final JdbcTemplate jdbc;
  private final ObjectMapper json;
  private final CategoryRepository categories;
  private final ServiceRequestRepository requests;
  private final UserAccountRepository users;

  public record Row(
      int line,
      String externalCode,
      String title,
      String description,
      long categoryId,
      RequestStatus status,
      RequestPriority priority,
      BigDecimal numericIndicator,
      boolean booleanIndicator,
      List<String> tags) {}

  public CsvImportService(
      JdbcTemplate jdbc,
      ObjectMapper json,
      CategoryRepository categories,
      ServiceRequestRepository requests,
      UserAccountRepository users) {
    this.jdbc = jdbc;
    this.json = json;
    this.categories = categories;
    this.requests = requests;
    this.users = users;
  }

  public Map<String, Object> preview(byte[] bytes, int userId) {
    if (bytes.length > 2_000_000)
      throw new ResponseStatusException(BAD_REQUEST, "Файл больше 2 МБ");
    List<Row> valid = new ArrayList<>();
    List<Map<String, Object>> errors = new ArrayList<>();
    Set<String> codes = new HashSet<>();
    var refs = categories.findAll();
    String text = new String(bytes, StandardCharsets.UTF_8).replaceFirst("^\uFEFF", "");
    try (var parser =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .get()
            .parse(new StringReader(text))) {
      if (!parser.getHeaderMap().keySet().containsAll(List.of("title", "description", "category")))
        throw new ResponseStatusException(BAD_REQUEST, "Нужны столбцы title,description,category");
      for (CSVRecord rec : parser) {
        int line = (int) rec.getRecordNumber() + 1;
        if (line > 1001) throw new ResponseStatusException(BAD_REQUEST, "Максимум 1000 строк");
        try {
          String code = value(rec, "externalCode", value(rec, "requestNumber", ""));
          String title = value(rec, "title", "");
          String description = value(rec, "description", "");
          String category = value(rec, "category", "");
          if (code.isBlank() || code.length() > 100 || !codes.add(code))
            throw new IllegalArgumentException("Пустой, повторный или слишком длинный внешний код");
          if (title.length() < 3 || title.length() > 150 || description.isBlank())
            throw new IllegalArgumentException("Проверьте заголовок и описание");
          long categoryId =
              refs.stream()
                  .filter(
                      c ->
                          c.isActive()
                              && (c.getCode().equals(category) || c.getName().equals(category)))
                  .findFirst()
                  .orElseThrow(
                      () -> new IllegalArgumentException("Нет активной категории: " + category))
                  .getId();
          String flag = value(rec, "booleanIndicator", "false");
          if (!List.of("true", "false").contains(flag))
            throw new IllegalArgumentException("booleanIndicator должен быть true или false");
          String numeric = value(rec, "numericIndicator", "");
          BigDecimal amount = numeric.isBlank() ? null : new BigDecimal(numeric);
          if (amount != null
              && (amount.abs().compareTo(new BigDecimal("9999999999.99")) > 0
                  || amount.scale() > 2))
            throw new IllegalArgumentException("Число вне NUMERIC(12,2)");
          var tags =
              Arrays.stream(value(rec, "tags", "").split(";"))
                  .filter(t -> !t.isBlank())
                  .map(String::trim)
                  .distinct()
                  .toList();
          if (tags.size() > 50 || tags.stream().anyMatch(t -> t.length() > 100))
            throw new IllegalArgumentException("Слишком длинные теги");
          valid.add(
              new Row(
                  line,
                  code,
                  title,
                  description,
                  categoryId,
                  RequestStatus.valueOf(value(rec, "status", "NEW")),
                  RequestPriority.valueOf(value(rec, "priority", "MEDIUM")),
                  amount,
                  Boolean.parseBoolean(flag),
                  tags));
        } catch (IllegalArgumentException e) {
          errors.add(Map.of("line", line, "message", e.getMessage()));
        }
      }
      String id = UUID.randomUUID().toString();
      jdbc.update("DELETE FROM csv_imports WHERE expires_at<now()");
      jdbc.update(
          "INSERT INTO csv_imports(id,user_id,payload,expires_at) VALUES (?::uuid,?,?,?)",
          id,
          userId,
          json.writeValueAsString(valid),
          Timestamp.from(Instant.now().plusSeconds(1800)));
      return Map.of(
          "previewId",
          id,
          "validCount",
          valid.size(),
          "errorCount",
          errors.size(),
          "errors",
          errors);
    } catch (IOException | UncheckedIOException e) {
      throw new ResponseStatusException(BAD_REQUEST, "Некорректный CSV", e);
    }
  }

  @Transactional
  public Map<String, Object> apply(UUID id, String mode, int userId) {
    if (!Set.of("NEW_ONLY", "UPSERT").contains(mode))
      throw new ResponseStatusException(BAD_REQUEST, "Режим NEW_ONLY или UPSERT");
    var saved =
        jdbc.queryForList(
            "SELECT payload FROM csv_imports WHERE id=? AND user_id=? AND NOT applied AND"
                + " expires_at>now() FOR UPDATE",
            id,
            userId);
    if (saved.isEmpty())
      throw new ResponseStatusException(
          CONFLICT, "Проверка истекла, уже применена или принадлежит другому пользователю");
    try {
      List<Row> rows =
          json.readValue(
              (String) saved.getFirst().get("payload"), new TypeReference<List<Row>>() {});
      int created = 0, updated = 0, skipped = 0;
      for (Row row : rows) {
        var ids =
            jdbc.queryForList(
                "SELECT public_id FROM requests WHERE external_code=?", row.externalCode());
        if (!ids.isEmpty() && mode.equals("NEW_ONLY")) {
          skipped++;
          continue;
        }
        ServiceRequest req =
            ids.isEmpty()
                ? new ServiceRequest()
                : requests.findByPublicId((UUID) ids.getFirst().get("public_id")).orElseThrow();
        req.setTitle(row.title());
        req.setDescription(row.description());
        req.setCategory(
            categories
                .findById(row.categoryId())
                .filter(Category::isActive)
                .orElseThrow(
                    () -> new ResponseStatusException(CONFLICT, "Категория стала неактивной")));
        req.setStatus(row.status());
        req.setPriority(row.priority());
        req.setNumericIndicator(row.numericIndicator());
        req.setBooleanIndicator(row.booleanIndicator());
        req.getTags().clear();
        req.getTags().addAll(row.tags());
        if (ids.isEmpty()) {
          req.setClient(users.findById(userId).orElseThrow());
          created++;
        } else updated++;
        requests.saveAndFlush(req);
        jdbc.update(
            "UPDATE requests SET external_code=? WHERE public_id=?",
            row.externalCode(),
            req.getPublicId());
      }
      jdbc.update("UPDATE csv_imports SET applied=true WHERE id=?", id);
      return Map.of("created", created, "updated", updated, "skipped", skipped);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private String value(CSVRecord record, String name, String fallback) {
    return record.isMapped(name) && record.isSet(name) && !record.get(name).isBlank()
        ? record.get(name).trim()
        : fallback;
  }
}
