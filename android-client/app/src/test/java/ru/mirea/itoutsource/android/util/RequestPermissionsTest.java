package ru.mirea.itoutsource.android.util;

import static org.junit.Assert.*;

import org.junit.Test;
import ru.mirea.itoutsource.android.model.ApiModels.*;

public class RequestPermissionsTest {
  @Test
  public void clientCanEditOnlyOwnNewRequest() {
    CurrentUser u = new CurrentUser();
    u.id = 1;
    u.role = "CLIENT";
    RequestItem r = new RequestItem();
    r.clientId = 1;
    r.status = "NEW";
    assertTrue(RequestPermissions.canEdit(u, r));
    r.status = "CLOSED";
    assertFalse(RequestPermissions.canEdit(u, r));
    r.status = "NEW";
    r.clientId = 2;
    assertFalse(RequestPermissions.canEdit(u, r));
  }

  @Test
  public void executorCannotEditAnotherExecutorsRequest() {
    CurrentUser u = new CurrentUser();
    u.id = 1;
    u.role = "EXECUTOR";
    RequestItem r = new RequestItem();
    assertTrue(RequestPermissions.canEdit(u, r));
    r.executorId = 2;
    assertFalse(RequestPermissions.canEdit(u, r));
    u.role = "ADMIN";
    assertTrue(RequestPermissions.canEdit(u, r));
  }
}
