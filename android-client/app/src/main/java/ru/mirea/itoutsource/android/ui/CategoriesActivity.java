package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import java.util.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.ui.adapter.SimpleListAdapter;

public final class CategoriesActivity extends ListActivity {
  private SimpleListAdapter<Category> adapter;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!requireSession()) return;
    setup("Категории");
    previous.setVisibility(View.GONE);
    next.setVisibility(View.GONE);
    adapter =
        new SimpleListAdapter<>(
            c -> {
              if (session.user().isAdmin()) show(c);
              else info(c.name + "\nКод: " + c.code + "\n" + (c.active ? "Активна" : "Неактивна"));
            });
    list.setAdapter(adapter);
    if (session.user().isAdmin()) button(actions, "Добавить", () -> edit(null));
    load();
  }

  @Override
  protected void load() {
    request(
        api.categories(),
        values -> {
          String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
          List<SimpleListAdapter.Item<Category>> rows = new ArrayList<>();
          for (Category c : values)
            if ((c.name + " " + c.code).toLowerCase(Locale.ROOT).contains(q))
              rows.add(
                  new SimpleListAdapter.Item<>(
                      c.name, c.code + " · " + (c.active ? "Активна" : "Неактивна"), c));
          adapter.submit(rows);
          loaded(rows.size(), 1, rows.size());
        },
        this::loadError);
  }

  private void show(Category c) {
    new AlertDialog.Builder(this)
        .setTitle(c.name)
        .setItems(
            new String[] {"Редактировать", c.active ? "Деактивировать" : "Активировать"},
            (d, w) -> {
              if (w == 0) edit(c);
              else
                confirm(
                    (c.active ? "Деактивировать" : "Активировать") + " категорию?",
                    () ->
                        request(
                            c.active ? api.deactivateCategory(c.id) : api.activateCategory(c.id),
                            x -> load()));
            })
        .show();
  }

  private void edit(Category c) {
    LinearLayout box = dialogForm();
    EditText code = input(box, "Код * (до 50 символов)", c == null ? null : c.code),
        name = input(box, "Название * (до 100 символов)", c == null ? null : c.name);
    TextView problem = text(box, "", 14);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(c == null ? "Новая категория" : "Категория")
            .setView(scroll(box))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create();
    d.setOnShowListener(
        v ->
            d.getButton(-1)
                .setOnClickListener(
                    w -> {
                      String k = code.getText().toString().trim(),
                          n = name.getText().toString().trim();
                      if (k.isEmpty() || k.length() > 50 || n.isEmpty() || n.length() > 100) {
                        problem.setText("Заполните код (1–50) и название (1–100 символов)");
                        return;
                      }
                      d.getButton(-1).setEnabled(false);
                      CategoryInput body = new CategoryInput(k, n);
                      request(
                          c == null ? api.createCategory(body) : api.updateCategory(c.id, body),
                          saved -> {
                            d.dismiss();
                            load();
                          },
                          msg -> {
                            problem.setText(msg);
                            d.getButton(-1).setEnabled(true);
                          });
                    }));
    d.show();
  }
}
