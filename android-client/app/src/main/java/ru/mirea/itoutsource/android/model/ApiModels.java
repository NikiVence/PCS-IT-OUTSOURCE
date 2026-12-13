package ru.mirea.itoutsource.android.model;

import java.math.BigDecimal;
import java.util.*;

/** JSON-контракты собственного backend КР3, а не демонстрационного Student Hub. */
public final class ApiModels {
  private ApiModels() {}

  public static class CurrentUser {
    public Integer id;
    public String username, fullName, email, role;
    public boolean active, mustChangePassword;

    public boolean isAdmin() {
      return "ADMIN".equals(role);
    }

    public boolean canCreate() {
      return isAdmin() || "CLIENT".equals(role);
    }
  }

  public static class LoginRequest {
    public final String username, password, type = "NATIVE";

    public LoginRequest(String u, String p) {
      username = u;
      password = p;
    }
  }

  public static class RefreshRequest {
    public final String refreshToken;

    public RefreshRequest(String t) {
      refreshToken = t;
    }
  }

  public static class PasswordRequest {
    public final String currentPassword, newPassword;

    public PasswordRequest(String c, String n) {
      currentPassword = c;
      newPassword = n;
    }
  }

  public static class AuthResponse {
    public String accessToken, refreshToken, tokenType;
    public long expiresIn;
    public CurrentUser user;
  }

  public static class Category {
    public Long id;
    public String code, name, createdAt;
    public boolean active;

    @Override
    public String toString() {
      return name + (active ? "" : " (неактивна)");
    }
  }

  public static class CategoryInput {
    public String code, name;

    public CategoryInput(String c, String n) {
      code = c;
      name = n;
    }
  }

  public static class RequestItem {
    public String publicId,
        title,
        description,
        categoryCode,
        categoryName,
        status,
        priority,
        takenAt,
        closedAt,
        createdAt,
        updatedAt;
    public Long requestNumber, categoryId, version;
    public Integer clientId, executorId, rating;
    public BigDecimal numericIndicator, computedIndicator;
    public Boolean booleanIndicator;
    public Set<String> tags = new LinkedHashSet<>();
    public boolean archived;
  }

  public static class RequestInput {
    public String title, description, status, priority;
    public Long categoryId, version;
    public Integer rating;
    public BigDecimal numericIndicator;
    public Boolean booleanIndicator;
    public Set<String> tags;
  }

  public static class RequestPage {
    public List<RequestItem> items = new ArrayList<>();
    public int page, size, totalPages;
    public long totalElements;
  }

  public static class Note {
    public Long id;
    public String text, authorName, createdAt;
    public Integer authorId;
    public boolean pinned;
  }

  public static class TextInput {
    public final String text;

    public TextInput(String t) {
      text = t;
    }
  }

  public static class TagInput {
    public final String tag;

    public TagInput(String t) {
      tag = t;
    }
  }

  public static class BulkInput {
    public List<String> publicIds;
    public String operation, status, tag;
  }

  public static class BulkResult {
    public String publicId, result, message;
  }

  public static class ImportError {
    public int line;
    public String message;
  }

  public static class ImportPreview {
    public String previewId;
    public int validCount, errorCount;
    public List<ImportError> errors = new ArrayList<>();
  }

  public static class ImportInput {
    public final String previewId, mode;

    public ImportInput(String id, String m) {
      previewId = id;
      mode = m;
    }
  }

  public static class ImportResult {
    public int created, updated, skipped;
  }

  public static class GroupCount {
    public String label;
    public long count;
  }

  public static class Summary {
    public long total, active, archived, flagged;
    public BigDecimal average;
    public List<GroupCount> byCategory, byStatus, byComputedIndicator;
  }

  public static class UserInput {
    public String username, fullName, email, role, temporaryPassword;
    public boolean active;
  }

  public static class ResetPassword {
    public final String temporaryPassword;

    public ResetPassword(String p) {
      temporaryPassword = p;
    }
  }

  public static class UserPage {
    public List<CurrentUser> content = new ArrayList<>();
    public long totalElements;
    public int totalPages;
  }

  public static class AuditEntry {
    public Long id;
    public String username,
        event_type,
        entity_type,
        entity_id,
        created_at,
        description,
        correlation_id;
  }

  public static class AuditPage {
    public List<AuditEntry> content = new ArrayList<>();
    public long totalElements;
  }

  public static class ApiError {
    public String message, error;
    public int status;
  }
}
