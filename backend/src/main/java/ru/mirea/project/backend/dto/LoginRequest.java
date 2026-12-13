package ru.mirea.project.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @jakarta.validation.constraints.Size(max=50) String username,
        @NotBlank String password
) {
}