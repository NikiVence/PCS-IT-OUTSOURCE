package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import android.widget.*;
import java.math.BigDecimal;
import java.util.*;
import ru.mirea.itoutsource.android.R;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.util.*;

public final class RequestEditActivity extends BaseActivity {
  private String id;
  private RequestItem item;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!requireSession()) return;
    id = getIntent().getStringExtra("id");
    page(id == null ? "Новая заявка" : "Изменить заявку", R.layout.activity_request_edit);
    if (id == null) {
      if (!session.user().canCreate()) {
        error("Создавать заявки может клиент или администратор");
        finish();
        return;
      }
      categories();
    } else
      request(
          api.request(id),
          i -> {
            item = i;
            if (i.archived || !RequestPermissions.canEdit(session.user(), i)) {
              error("Редактирование недоступно");
              return;
            }
            categories();
          });
  }

  private void categories() {
    request(
        api.categories(),
        all -> {
          List<Category> categories = new ArrayList<>();
          for (Category c : all)
            if (c.active || (item != null && Objects.equals(c.id, item.categoryId)))
              categories.add(c);
          draw(categories);
        });
  }

  private void draw(List<Category> categories) {
    EditText title = findViewById(R.id.req_title), description = findViewById(R.id.req_description);
    title.setText(item == null ? "" : item.title);
    description.setText(item == null ? "" : item.description);
    int catIdx = 0;
    for (int i = 0; i < categories.size(); i++)
      if (item != null && Objects.equals(categories.get(i).id, item.categoryId)) catIdx = i;
    Spinner category = bind(R.id.req_category, categories, catIdx);
    List<String> priorities = new ArrayList<>();
    for (String s : UiText.PRIORITIES) priorities.add(UiText.priority(s));
    int pr =
        item == null ? 1 : Math.max(0, Arrays.asList(UiText.PRIORITIES).indexOf(item.priority));
    Spinner priority = bind(R.id.req_priority, priorities, pr);
    List<String> statusLabels = new ArrayList<>();
    for (String s : UiText.STATUSES) statusLabels.add(UiText.status(s));
    Spinner status =
        bind(
            R.id.req_status,
            statusLabels,
            item == null ? 0 : Math.max(0, Arrays.asList(UiText.STATUSES).indexOf(item.status)));
    status.setEnabled(item != null && !"CLIENT".equals(session.user().role));
    EditText number = findViewById(R.id.req_number);
    number.setText(
        item == null || item.numericIndicator == null ? "" : item.numericIndicator.toPlainString());
    Spinner flag =
        bind(
            R.id.req_flag,
            Arrays.asList("Не задан", "Да", "Нет"),
            item == null || item.booleanIndicator == null ? 0 : item.booleanIndicator ? 1 : 2);
    EditText tags = findViewById(R.id.req_tags), rating = findViewById(R.id.req_rating);
    tags.setText(item == null || item.tags == null ? "" : String.join(", ", item.tags));
    rating.setText(item == null || item.rating == null ? "" : item.rating.toString());
    rating.setEnabled(item != null);
    Button save = findViewById(R.id.req_save);
    save.setOnClickListener(
        v -> {
          Long categoryId =
              categories.isEmpty() ? null : categories.get(category.getSelectedItemPosition()).id;
          String error =
              RequestValidator.error(
                  title.getText().toString(),
                  description.getText().toString(),
                  categoryId,
                  number.getText().toString(),
                  rating.getText().toString(),
                  tags.getText().toString());
          if (error != null) {
            error(error);
            return;
          }
          RequestInput in = new RequestInput();
          in.title = title.getText().toString().trim();
          in.description = description.getText().toString().trim();
          in.categoryId = categoryId;
          in.priority = UiText.PRIORITIES[priority.getSelectedItemPosition()];
          in.status = item == null ? null : UiText.STATUSES[status.getSelectedItemPosition()];
          in.version = item == null ? null : item.version;
          in.numericIndicator =
              number.length() == 0 ? null : new BigDecimal(number.getText().toString().trim());
          in.booleanIndicator =
              flag.getSelectedItemPosition() == 0 ? null : flag.getSelectedItemPosition() == 1;
          in.tags = RequestValidator.tags(tags.getText().toString());
          in.rating = rating.length() == 0 ? null : Integer.valueOf(rating.getText().toString());
          save.setEnabled(false);
          request(
              item == null ? api.createRequest(in) : api.updateRequest(id, in),
              saved -> {
                setResult(RESULT_OK);
                finish();
              },
              msg -> {
                error(msg);
                save.setEnabled(true);
              });
        });
  }

  private Spinner bind(int id, List<?> values, int selected) {
    Spinner spinner = findViewById(id);
    ArrayAdapter<Object> adapter =
        new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, new ArrayList<Object>(values));
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinner.setAdapter(adapter);
    spinner.setSelection(selected);
    return spinner;
  }
}
