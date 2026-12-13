package ru.mirea.project.backend.dto.request;

import java.time.LocalDateTime;

public record RequestNoteResponse(
        Long id,
        String text,
        Integer authorId,
        String authorName,
        LocalDateTime createdAt,
        boolean pinned
) {
}
