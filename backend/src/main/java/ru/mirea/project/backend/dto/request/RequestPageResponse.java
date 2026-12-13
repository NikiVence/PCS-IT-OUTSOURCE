package ru.mirea.project.backend.dto.request;

import java.util.List;

public record RequestPageResponse(
        List<RequestResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
