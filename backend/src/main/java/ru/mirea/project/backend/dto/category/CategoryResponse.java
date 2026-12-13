package ru.mirea.project.backend.dto.category;

import java.time.LocalDateTime;

public record CategoryResponse(
        Long id,
        String code,
        String name,
        boolean active,
        LocalDateTime createdAt
) {
}
