package ru.mirea.project.backend.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ServiceRequestTest {

    @Test
    void calculatesIndicatorFromNumberAndBooleanFlag() {
        ServiceRequest request = new ServiceRequest();
        request.setNumericIndicator(new BigDecimal("12.50"));

        request.setBooleanIndicator(true);
        request.updateComputedIndicator();
        assertEquals(new BigDecimal("12.50"), request.getComputedIndicator());

        request.setBooleanIndicator(false);
        request.updateComputedIndicator();
        assertEquals(BigDecimal.ZERO, request.getComputedIndicator());
    }

    @Test
    void leavesComputedIndicatorNullWhenNumberIsMissing() {
        ServiceRequest request = new ServiceRequest();
        request.setBooleanIndicator(true);
        request.updateComputedIndicator();

        assertNull(request.getComputedIndicator());
    }
}
