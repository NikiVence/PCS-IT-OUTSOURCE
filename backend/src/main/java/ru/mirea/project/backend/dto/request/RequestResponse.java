package ru.mirea.project.backend.dto.request;

import ru.mirea.project.backend.domain.RequestPriority;
import ru.mirea.project.backend.domain.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

public record RequestResponse(
        UUID publicId,
        Long requestNumber,
        String title,
        String description,
        Long categoryId,
        String categoryCode,
        String categoryName,
        RequestStatus status,
        RequestPriority priority,
        Integer clientId,
        Integer executorId,
        LocalDateTime takenAt,
        LocalDateTime closedAt,
        Integer rating,
        BigDecimal numericIndicator,
        Boolean booleanIndicator,
        BigDecimal computedIndicator,
        Set<String> tags,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version,
        boolean archived
) {
}
