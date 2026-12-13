package ru.mirea.project.backend.dto.request;

import ru.mirea.project.backend.domain.RequestStatus;

import java.math.BigDecimal;

public record RequestFilters(
        String search,
        Long categoryId,
        RequestStatus status,
        Boolean booleanIndicator,
        BigDecimal computedIndicator,
        String tag,
        Boolean archived,
        BigDecimal numericIndicator,
        NumericOperation numericOp
) {
}
