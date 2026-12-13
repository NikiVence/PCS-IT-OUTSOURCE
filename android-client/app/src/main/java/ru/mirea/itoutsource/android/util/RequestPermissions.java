package ru.mirea.itoutsource.android.util;

import java.util.Objects;
import ru.mirea.itoutsource.android.model.ApiModels.*;

public final class RequestPermissions {
  private RequestPermissions() {}

  public static boolean canEdit(CurrentUser user, RequestItem item) {
    if (user == null) return false;
    if (user.isAdmin()) return true;
    if ("CLIENT".equals(user.role))
      return "NEW".equals(item.status) && Objects.equals(user.id, item.clientId);
    return "EXECUTOR".equals(user.role)
        && (item.executorId == null || Objects.equals(user.id, item.executorId));
  }
}
