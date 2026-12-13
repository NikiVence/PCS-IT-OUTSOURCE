package ru.mirea.itoutsource.android.util;

import static org.junit.Assert.*;

import org.junit.Test;

public class PasswordPolicyTest {
  @Test
  public void rejectsShortPassword() {
    assertNotNull(PasswordPolicy.error("short"));
  }

  @Test
  public void countsUtf8BytesRatherThanCharacters() {
    assertNotNull(PasswordPolicy.error("я".repeat(37)));
    assertNull(PasswordPolicy.error("я".repeat(36)));
  }

  @Test
  public void acceptsBoundaryAndRejectsNull() {
    assertNull(PasswordPolicy.error("a".repeat(12)));
    assertNull(PasswordPolicy.error("a".repeat(72)));
    assertNotNull(PasswordPolicy.error("a".repeat(73)));
    assertNotNull(PasswordPolicy.error(null));
  }
}
