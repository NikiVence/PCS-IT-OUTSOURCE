package ru.mirea.project.backend.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import ru.mirea.project.backend.domain.RequestStatus;

import java.util.List;
import java.util.UUID;

public record BulkRequest(
        @NotEmpty
        List<@NotNull UUID> publicIds,
        @NotNull
        BulkRequestOperation operation,
        RequestStatus status,
        String tag
) {
}
