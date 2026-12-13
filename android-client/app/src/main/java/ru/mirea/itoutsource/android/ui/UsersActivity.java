package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import java.util.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.ui.adapter.SimpleListAdapter;
import ru.mirea.itoutsource.android.util.*;

public final class UsersActivity extends ListActivity {
  private SimpleListAdapter<CurrentUser> adapter;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!adminOnly()) return;
    setup("Пользователи");
    search.setVisibility(View.GONE);
    actions.removeAllViews();
    button(actions, "Обновить", this::load);
    button(actions, "Добавить", () -> edit(null));
    adapter =
        new SimpleListAdapter<>(
            u ->
                new AlertDialog.Builder(this)
                    .setTitle(u.username)
                    .setItems(
                        new String[] {"Редактировать", "Сбросить пароль"},
                        (d, w) -> {
                          if (w == 0) edit(u);
                          else reset(u);
                        })
                    .show());
    list.setAdapter(adapter);
    load();
  }

  @Override
  protected void load() {
    request(
        api.users(page, 20),
        p -> {
          List<SimpleListAdapter.Item<CurrentUser>> rows = new ArrayList<>();
          for (CurrentUser u : p.content)
            rows.add(
                new SimpleListAdapter.Item<>(
                    u.fullName + " (@" + u.username + ")",
                    u.email
                        + "\n"
                        + UiText.role(u.role)
                        + " · "
                        + (u.active ? "Активен" : "Отключён")
                        + (u.mustChangePassword ? " · Временный пароль" : ""),
                    u));
          adapter.submit(rows);
          loaded(p.totalElements, p.totalPages, rows.size());
        },
        this::loadError);
  }

  private void edit(CurrentUser u) {
    LinearLayout box = dialogForm();
    EditText username = input(box, "Логин *", u == null ? null : u.username),
        name = input(box, "ФИО *", u == null ? null : u.fullName),
        email = input(box, "Email *", u == null ? null : u.email, 33);
    String[] roles = {"CLIENT", "EXECUTOR", "ADMIN"};
    Spinner role =
        spinner(
            box,
            "Роль",
            Arrays.asList("Клиент", "Исполнитель", "Администратор"),
            u == null ? 0 : Math.max(0, Arrays.asList(roles).indexOf(u.role)));
    CheckBox active = new CheckBox(this);
    active.setText("Активная учётная запись");
    active.setChecked(u == null || u.active);
    box.addView(active);
    EditText password =
        input(
            box,
            u == null ? "Временный пароль *" : "Новый временный пароль (необязательно)",
            null,
            129);
    TextView problem = text(box, "", 14);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(u == null ? "Новый пользователь" : "Пользователь")
            .setView(scroll(box))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create();
    d.setOnShowListener(
        v ->
            d.getButton(-1)
                .setOnClickListener(
                    w -> {
                      String un = username.getText().toString().trim(),
                          nm = name.getText().toString().trim(),
                          em = email.getText().toString().trim(),
                          pw = password.getText().toString();
                      if (un.length() < 3
                          || un.length() > 50
                          || nm.isEmpty()
                          || nm.length() > 100) {
                        problem.setText("Логин: 3–50 символов; ФИО: 1–100 символов");
                        return;
                      }
                      if (em.length() > 100 || !Patterns.EMAIL_ADDRESS.matcher(em).matches()) {
                        problem.setText("Введите корректный email (до 100 символов)");
                        return;
                      }
                      if (u == null || !pw.isEmpty()) {
                        String e = PasswordPolicy.error(pw);
                        if (e != null) {
                          problem.setText(e);
                          return;
                        }
                      }
                      UserInput in = new UserInput();
                      in.username = un;
                      in.fullName = nm;
                      in.email = em;
                      in.role = roles[role.getSelectedItemPosition()];
                      in.active = active.isChecked();
                      in.temporaryPassword = pw.isEmpty() ? null : pw;
                      d.getButton(-1).setEnabled(false);
                      request(
                          u == null ? api.createUser(in) : api.updateUser(u.id, in),
                          saved -> {
                            password.setText("");
                            d.dismiss();
                            if (u != null && Objects.equals(u.id, session.user().id)) {
                              session.clear();
                              loginScreen();
                            } else load();
                          },
                          msg -> {
                            problem.setText(msg);
                            d.getButton(-1).setEnabled(true);
                          });
                    }));
    d.show();
  }

  private void reset(CurrentUser u) {
    LinearLayout box = dialogForm();
    text(
        box,
        "Все сеансы пользователя будут завершены. При следующем входе он должен сменить пароль.",
        16);
    EditText password = input(box, "Новый временный пароль", null, 129);
    TextView problem = text(box, "", 14);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle("Сброс: " + u.username)
            .setView(scroll(box))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сбросить", null)
            .create();
    d.setOnShowListener(
        v ->
            d.getButton(-1)
                .setOnClickListener(
                    w -> {
                      String p = password.getText().toString(), e = PasswordPolicy.error(p);
                      if (e != null) {
                        problem.setText(e);
                        return;
                      }
                      d.getButton(-1).setEnabled(false);
                      request(
                          api.resetPassword(u.id, new ResetPassword(p)),
                          x -> {
                            password.setText("");
                            d.dismiss();
                            if (Objects.equals(u.id, session.user().id)) {
                              session.clear();
                              loginScreen();
                            } else {
                              load();
                              info(
                                  "Пароль сброшен. Передайте временный пароль пользователю"
                                      + " отдельно.");
                            }
                          },
                          msg -> {
                            problem.setText(msg);
                            d.getButton(-1).setEnabled(true);
                          });
                    }));
    d.show();
  }
}
