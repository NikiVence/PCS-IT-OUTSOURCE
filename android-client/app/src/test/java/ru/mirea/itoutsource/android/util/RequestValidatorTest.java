package ru.mirea.itoutsource.android.util;

import static org.junit.Assert.*;

import org.junit.Test;

public class RequestValidatorTest {
  @Test
  public void validatesRequiredValues() {
    assertNotNull(RequestValidator.error("ab", "description", 1L, "", "", ""));
    assertNotNull(RequestValidator.error("Title", " ", 1L, "", "", ""));
    assertNotNull(RequestValidator.error("Title", "description", null, "", "", ""));
  }

  @Test
  public void validatesNumericPrecision() {
    assertNull(RequestValidator.error("Title", "description", 1L, "9999999999.99", "5", ""));
    assertNotNull(RequestValidator.error("Title", "description", 1L, "10000000000", "", ""));
    assertNotNull(RequestValidator.error("Title", "description", 1L, "1.001", "", ""));
    assertNotNull(RequestValidator.error("Title", "description", 1L, "abc", "", ""));
  }

  @Test
  public void validatesRatingAndTags() {
    assertNotNull(RequestValidator.error("Title", "description", 1L, "", "6", ""));
    assertNotNull(RequestValidator.error("Title", "description", 1L, "", "", "a".repeat(101)));
    assertEquals(2, RequestValidator.tags("a, b; a;;").size());
  }
}
