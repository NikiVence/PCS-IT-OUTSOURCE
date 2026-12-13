package ru.mirea.project.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RequestTag(
        @NotBlank
        @Size(max = 100)
        String tag
) {
}
