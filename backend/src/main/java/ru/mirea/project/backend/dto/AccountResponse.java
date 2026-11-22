package ru.mirea.project.backend.dto;

import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.domain.UserRole;

public record AccountResponse(
    Integer id,
    String username,
    String fullName,
    String email,
    UserRole role,
    boolean active,
    boolean mustChangePassword) {
  public static AccountResponse from(UserAccount user) {
    return new AccountResponse(
        user.getId(),
        user.getUsername(),
        user.getFullName(),
        user.getEmail(),
        user.getRole(),
        user.isActive(),
        user.isMustChangePassword());
  }
}
