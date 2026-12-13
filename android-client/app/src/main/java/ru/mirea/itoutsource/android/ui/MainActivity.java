package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import ru.mirea.itoutsource.android.R;
import ru.mirea.itoutsource.android.util.UiText;

public final class MainActivity extends BaseActivity {
  private boolean passwordShown;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!requireSession()) return;
    form("IT Outsource");
    toolbar.setNavigationIcon(null);
    toolbar.inflateMenu(R.menu.main);
    toolbar.setOnMenuItemClickListener(
        item -> {
          int id = item.getItemId();
          if (id == R.id.nav_password) {
            passwordDialog(false, this::load);
            return true;
          }
          if (id == R.id.nav_logout) {
            confirm("Завершить сеанс на этом устройстве?", this::logout);
            return true;
          }
          if (session.user() == null || session.user().mustChangePassword) return true;
          if (id == R.id.nav_requests) open(RequestsActivity.class);
          else if (id == R.id.nav_analytics) open(AnalyticsActivity.class);
          else if (id == R.id.nav_categories) open(CategoriesActivity.class);
          else if (id == R.id.nav_users) open(UsersActivity.class);
          else if (id == R.id.nav_audit) open(AuditActivity.class);
          return true;
        });
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (session.hasAccessToken()) load();
  }

  private void load() {
    request(
        api.me(),
        u -> {
          session.setUser(u);
          fields.removeAllViews();
          text(fields, "Рабочее пространство поддержки", 26);
          text(fields, u.fullName + "\n@" + u.username + " · " + UiText.role(u.role), 18);
          toolbar.getMenu().findItem(R.id.nav_users).setVisible(u.isAdmin());
          toolbar.getMenu().findItem(R.id.nav_audit).setVisible(u.isAdmin());
          if (u.mustChangePassword) {
            text(fields, "Для продолжения необходимо сменить временный пароль", 18);
            if (!passwordShown) {
              passwordShown = true;
              passwordDialog(
                  true,
                  () -> {
                    passwordShown = false;
                    load();
                  });
            }
            return;
          }
          button(fields, "Заявки", () -> open(RequestsActivity.class));
          button(fields, "Статистика", () -> open(AnalyticsActivity.class));
          button(fields, "Категории", () -> open(CategoriesActivity.class));
          if (u.isAdmin()) {
            button(fields, "Пользователи", () -> open(UsersActivity.class));
            button(fields, "Аудит", () -> open(AuditActivity.class));
          }
          button(fields, "Сменить пароль", () -> passwordDialog(false, this::load));
          button(fields, "Выйти", () -> confirm("Завершить сеанс?", this::logout));
        });
  }
}
