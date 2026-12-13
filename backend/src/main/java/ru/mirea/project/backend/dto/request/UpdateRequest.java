package ru.mirea.project.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mirea.project.backend.domain.RequestPriority;
import ru.mirea.project.backend.domain.RequestStatus;

import java.math.BigDecimal;
import java.util.Set;

public record UpdateRequest(
        @NotBlank
        @Size(min = 3, max = 150)
        String title,

        @NotBlank
        String description,

        @NotNull
        Long categoryId,

        @NotNull
        RequestStatus status,

        @NotNull
        RequestPriority priority,

        @Min(1)
        @Max(5)
        Integer rating,

        @jakarta.validation.constraints.Digits(integer = 10, fraction = 2)
        BigDecimal numericIndicator,

        Boolean booleanIndicator,

        @Size(max = 50)
        Set<@NotBlank @Size(max = 100) String> tags,

        @NotNull
        Long version
) {
}
