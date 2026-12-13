package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import java.util.List;
import ru.mirea.itoutsource.android.model.ApiModels.GroupCount;
import ru.mirea.itoutsource.android.util.UiText;

public final class AnalyticsActivity extends BaseActivity {
  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!requireSession()) return;
    form("Статистика");
    load();
  }

  private void load() {
    request(
        api.summary(),
        s -> {
          fields.removeAllViews();
          button(fields, "Обновить", this::load);
          text(fields, "Обзор заявок", 26);
          text(
              fields,
              "Всего: "
                  + s.total
                  + "\nАктивных: "
                  + s.active
                  + "\nВ архиве: "
                  + s.archived
                  + "\nС флагом: "
                  + s.flagged
                  + "\nСредний показатель: "
                  + UiText.text(s.average),
              20);
          group("По категориям", s.byCategory, false);
          group("По статусам", s.byStatus, true);
          group("По вычисляемому показателю", s.byComputedIndicator, false);
        });
  }

  private void group(String title, List<GroupCount> groups, boolean status) {
    text(fields, title, 22);
    if (groups == null || groups.isEmpty()) {
      text(fields, "Пока нет данных", 16);
      return;
    }
    for (GroupCount g : groups)
      text(fields, (status ? UiText.status(g.label) : g.label) + ": " + g.count, 18);
  }
}
