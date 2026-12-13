package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import java.util.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.ui.adapter.SimpleListAdapter;
import ru.mirea.itoutsource.android.util.UiText;

public final class AuditActivity extends ListActivity {
  private SimpleListAdapter<AuditEntry> adapter;
  private String sort = "created_at", direction = "DESC";

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!adminOnly()) return;
    setup("Аудит");
    adapter =
        new SimpleListAdapter<>(
            i ->
                info(
                    i.event_type
                        + "\n"
                        + i.description
                        + "\nОбъект: "
                        + UiText.text(i.entity_type)
                        + " "
                        + UiText.text(i.entity_id)
                        + "\nCorrelation ID: "
                        + UiText.text(i.correlation_id)));
    list.setAdapter(adapter);
    button(actions, "Сортировка", this::sortDialog);
    load();
  }

  @Override
  protected void load() {
    Map<String, String> q = new LinkedHashMap<>();
    q.put("search", search.getText().toString().trim());
    q.put("page", Integer.toString(page));
    q.put("size", "30");
    q.put("sortBy", sort);
    q.put("direction", direction);
    request(
        api.audit(q),
        p -> {
          List<SimpleListAdapter.Item<AuditEntry>> rows = new ArrayList<>();
          for (AuditEntry i : p.content)
            rows.add(
                new SimpleListAdapter.Item<>(
                    UiText.text(i.username) + " · " + i.event_type,
                    UiText.date(i.created_at) + "\n" + i.description,
                    i));
          adapter.submit(rows);
          loaded(p.totalElements, (int) ((p.totalElements + 29) / 30), rows.size());
        },
        this::loadError);
  }

  private void sortDialog() {
    String[] keys = {"created_at", "username", "event_type"};
    LinearLayout box = dialogForm();
    Spinner field =
        spinner(
            box,
            "Поле",
            Arrays.asList("Дата", "Пользователь", "Событие"),
            Arrays.asList(keys).indexOf(sort));
    Spinner dir =
        spinner(
            box,
            "Порядок",
            Arrays.asList("По убыванию", "По возрастанию"),
            "ASC".equals(direction) ? 1 : 0);
    new AlertDialog.Builder(this)
        .setTitle("Сортировка аудита")
        .setView(box)
        .setNegativeButton("Отмена", null)
        .setPositiveButton(
            "Применить",
            (d, w) -> {
              sort = keys[field.getSelectedItemPosition()];
              direction = dir.getSelectedItemPosition() == 0 ? "DESC" : "ASC";
              page = 0;
              load();
            })
        .show();
  }
}
