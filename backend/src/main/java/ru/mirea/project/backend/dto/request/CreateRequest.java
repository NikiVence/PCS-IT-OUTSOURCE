package ru.mirea.project.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mirea.project.backend.domain.RequestPriority;

import java.math.BigDecimal;
import java.util.Set;

public record CreateRequest(
        @NotBlank
        @Size(min = 3, max = 150)
        String title,

        @NotBlank
        String description,

        @NotNull
        Long categoryId,

        RequestPriority priority,

        @jakarta.validation.constraints.Digits(integer = 10, fraction = 2)
        BigDecimal numericIndicator,

        Boolean booleanIndicator,

        @Size(max = 50)
        Set<@NotBlank @Size(max = 100) String> tags
) {
}
