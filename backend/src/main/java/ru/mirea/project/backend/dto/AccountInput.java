package ru.mirea.project.backend.dto;

import jakarta.validation.constraints.*;
import ru.mirea.project.backend.domain.UserRole;

public record AccountInput(
    @NotBlank @Size(min = 3, max = 50) String username,
    @NotBlank @Size(max = 100) String fullName,
    @NotBlank @Email @Size(max = 100) String email,
    @NotNull UserRole role,
    boolean active,
    String temporaryPassword) {}
