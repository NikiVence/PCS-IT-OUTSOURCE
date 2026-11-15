package ru.mirea.project.backend.dto.request;

import java.util.UUID;

public record BulkRequestResult(
        UUID publicId,
        String result,
        String message
) {
}
