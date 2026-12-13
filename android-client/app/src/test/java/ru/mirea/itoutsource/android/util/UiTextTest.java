package ru.mirea.itoutsource.android.util;

import static org.junit.Assert.*;

import org.junit.Test;

public class UiTextTest {
  @Test
  public void mapsEveryBackendStatus() {
    for (String s : UiText.STATUSES) assertNotEquals(s, UiText.status(s));
    assertEquals("Новая", UiText.status("NEW"));
    assertEquals("FUTURE", UiText.status("FUTURE"));
    assertEquals("—", UiText.status(null));
  }

  @Test
  public void parsesBackendLocalDateTime() {
    assertEquals("23.11.2026 12:50", UiText.date("2026-11-23T12:50:55"));
  }

  @Test
  public void supportsOnlyBackendPriorities() {
    assertArrayEquals(new String[] {"LOW", "MEDIUM", "HIGH"}, UiText.PRIORITIES);
  }
}
