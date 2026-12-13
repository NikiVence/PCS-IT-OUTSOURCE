package ru.mirea.itoutsource.android.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import okhttp3.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.ui.adapter.RequestAdapter;
import ru.mirea.itoutsource.android.util.*;

public final class RequestsActivity extends ListActivity {
  private final Map<String, String> filters = new LinkedHashMap<>();
  private RequestAdapter adapter;
  private Button bulk;
  private final ActivityResultLauncher<String[]> importPicker =
      registerForActivityResult(
          new ActivityResultContracts.OpenDocument(),
          uri -> {
            if (uri != null) preview(uri);
          });
  private final ActivityResultLauncher<String> exportPicker =
      registerForActivityResult(
          new ActivityResultContracts.CreateDocument("text/csv"),
          uri -> {
            if (uri != null) export(uri);
          });

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!requireSession()) return;
    setup("Заявки");
    if (b != null) {
      page = b.getInt("page");
      String json = b.getString("filters");
      if (json != null) {
        Map<String, String> saved =
            new com.google.gson.Gson()
                .fromJson(
                    json,
                    new com.google.gson.reflect.TypeToken<Map<String, String>>() {}.getType());
        if (saved != null) filters.putAll(saved);
      }
    }
    adapter =
        new RequestAdapter(
            i ->
                startActivity(
                    new Intent(this, RequestDetailActivity.class).putExtra("id", i.publicId)),
            this::selectionChanged);
    list.setAdapter(adapter);
    button(actions, "Фильтры", this::filtersDialog);
    button(actions, "Сортировка", this::sortDialog);
    if (session.user().canCreate()) {
      Button create = button(actions, "Добавить", () -> open(RequestEditActivity.class));
      actions.removeView(create);
      actions.addView(create, 0);
    }
    button(actions, "Выделить страницу", () -> adapter.selectPage());
    bulk = button(actions, "Действия (0)", this::bulkDialog);
    bulk.setEnabled(false);
    button(actions, "Снять выделение", () -> adapter.clearSelection());
    button(actions, "Экспорт CSV", () -> exportPicker.launch("requests.csv"));
    if (session.user().isAdmin())
      button(
          actions,
          "Импорт CSV",
          () ->
              importPicker.launch(
                  new String[] {"text/*", "application/csv", "application/octet-stream"}));
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (adapter != null) load();
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    out.putInt("page", page);
    out.putString("filters", new com.google.gson.Gson().toJson(filters));
    super.onSaveInstanceState(out);
  }

  private Map<String, String> query(boolean paging) {
    Map<String, String> q = new LinkedHashMap<>(filters);
    String s = search.getText().toString().trim();
    if (!s.isEmpty()) q.put("search", s);
    if (paging) {
      q.put("page", Integer.toString(page));
      q.put("size", "20");
    }
    return q;
  }

  @Override
  protected void load() {
    request(
        api.requests(query(true)),
        p -> {
          adapter.submit(p.items);
          loaded(p.totalElements, p.totalPages, p.items.size());
        },
        this::loadError);
  }

  private void selectionChanged() {
    if (bulk != null) {
      int n = adapter.selected().size();
      bulk.setText("Действия (" + n + ")");
      bulk.setEnabled(n > 0);
    }
  }

  private int valueIndex(String[] values, String value) {
    for (int i = 0; i < values.length; i++) if (Objects.equals(values[i], value)) return i;
    return 0;
  }

  private void filtersDialog() {
    request(
        api.categories(),
        categories -> {
          LinearLayout box = dialogForm();
          String[] statusKeys = {"", "NEW", "IN_PROGRESS", "WAITING", "RESOLVED", "CLOSED"};
          List<String> labels = new ArrayList<>();
          labels.add("Любой статус");
          for (String s : UiText.STATUSES) labels.add(UiText.status(s));
          Spinner status =
              spinner(box, "Статус", labels, valueIndex(statusKeys, filters.get("status")));
          List<Object> cats = new ArrayList<>();
          cats.add("Любая категория");
          cats.addAll(categories);
          int chosen = 0;
          for (int i = 0; i < categories.size(); i++)
            if (Objects.equals(String.valueOf(categories.get(i).id), filters.get("categoryId")))
              chosen = i + 1;
          Spinner cat = spinner(box, "Категория", cats, chosen);
          Spinner flag =
              spinner(
                  box,
                  "Логический показатель",
                  Arrays.asList("Любой", "Да", "Нет"),
                  filters.containsKey("booleanIndicator")
                      ? ("true".equals(filters.get("booleanIndicator")) ? 1 : 2)
                      : 0);
          Spinner archive =
              spinner(
                  box,
                  "Архив",
                  Arrays.asList("Только активные", "Только архив", "Все"),
                  "true".equals(filters.get("includeArchived"))
                      ? 2
                      : ("true".equals(filters.get("archived")) ? 1 : 0));
          EditText tag = input(box, "Тег", filters.get("tag"));
          EditText numeric =
              input(box, "Числовой показатель", filters.get("numericIndicator"), 8194);
          String[] ops = {"EQ", "GT", "GTE", "LT", "LTE"};
          Spinner op =
              spinner(
                  box,
                  "Сравнение",
                  Arrays.asList("=", ">", "≥", "<", "≤"),
                  valueIndex(ops, filters.get("numericOp")));
          EditText computed =
              input(
                  box,
                  "Вычисляемый показатель (точное значение)",
                  filters.get("computedIndicator"),
                  8194);
          TextView problem = text(box, "", 14);
          AlertDialog d =
              new AlertDialog.Builder(this)
                  .setTitle("Фильтры заявок")
                  .setView(scroll(box))
                  .setNegativeButton("Отмена", null)
                  .setNeutralButton(
                      "Сбросить",
                      (v, w) -> {
                        filters.clear();
                        page = 0;
                        load();
                      })
                  .setPositiveButton("Применить", null)
                  .create();
          d.setOnShowListener(
              v ->
                  d.getButton(-1)
                      .setOnClickListener(
                          w -> {
                            try {
                              if (numeric.length() > 0)
                                new BigDecimal(numeric.getText().toString());
                              if (computed.length() > 0)
                                new BigDecimal(computed.getText().toString());
                            } catch (NumberFormatException e) {
                              problem.setText("Число должно быть записано через точку");
                              return;
                            }
                            for (String key :
                                Arrays.asList(
                                    "status",
                                    "categoryId",
                                    "booleanIndicator",
                                    "archived",
                                    "includeArchived",
                                    "tag",
                                    "numericIndicator",
                                    "numericOp",
                                    "computedIndicator")) filters.remove(key);
                            if (status.getSelectedItemPosition() > 0)
                              filters.put("status", statusKeys[status.getSelectedItemPosition()]);
                            if (cat.getSelectedItemPosition() > 0)
                              filters.put(
                                  "categoryId",
                                  String.valueOf(
                                      categories.get(cat.getSelectedItemPosition() - 1).id));
                            if (flag.getSelectedItemPosition() > 0)
                              filters.put(
                                  "booleanIndicator",
                                  flag.getSelectedItemPosition() == 1 ? "true" : "false");
                            if (archive.getSelectedItemPosition() == 2)
                              filters.put("includeArchived", "true");
                            else
                              filters.put(
                                  "archived",
                                  archive.getSelectedItemPosition() == 1 ? "true" : "false");
                            if (tag.length() > 0)
                              filters.put("tag", tag.getText().toString().trim());
                            if (numeric.length() > 0) {
                              filters.put("numericIndicator", numeric.getText().toString());
                              filters.put("numericOp", ops[op.getSelectedItemPosition()]);
                            }
                            if (computed.length() > 0)
                              filters.put("computedIndicator", computed.getText().toString());
                            page = 0;
                            adapter.clearSelection();
                            d.dismiss();
                            load();
                          }));
          d.show();
        });
  }

  private void sortDialog() {
    String[] keys = {
      "createdAt", "updatedAt", "requestNumber", "title", "priority", "numericIndicator"
    };
    String[] names = {
      "Дата создания", "Дата изменения", "Номер", "Название", "Приоритет", "Числовой показатель"
    };
    LinearLayout box = dialogForm();
    Spinner sort =
        spinner(box, "Поле", Arrays.asList(names), valueIndex(keys, filters.get("sortBy")));
    Spinner dir =
        spinner(
            box,
            "Порядок",
            Arrays.asList("По убыванию", "По возрастанию"),
            "ASC".equals(filters.get("direction")) ? 1 : 0);
    new AlertDialog.Builder(this)
        .setTitle("Сортировка")
        .setView(box)
        .setNegativeButton("Отмена", null)
        .setPositiveButton(
            "Применить",
            (d, w) -> {
              filters.put("sortBy", keys[sort.getSelectedItemPosition()]);
              filters.put("direction", dir.getSelectedItemPosition() == 1 ? "ASC" : "DESC");
              page = 0;
              load();
            })
        .show();
  }

  private void bulkDialog() {
    if (adapter.selected().isEmpty()) return;
    if (adapter.selected().size() > 100) {
      error("Не более 100 заявок за одну операцию");
      return;
    }
    String[] operations = {"ARCHIVE", "RESTORE", "CHANGE_STATUS", "ADD_TAG", "REMOVE_TAG"};
    LinearLayout box = dialogForm();
    Spinner op =
        spinner(
            box,
            "Операция",
            Arrays.asList(
                "В архив", "Восстановить", "Сменить статус", "Добавить тег", "Удалить тег"),
            0);
    List<String> statuses = new ArrayList<>();
    for (String s : UiText.STATUSES) statuses.add(UiText.status(s));
    Spinner status = spinner(box, "Статус (для смены статуса)", statuses, 0);
    EditText tag = input(box, "Тег (для операции с тегами)", null);
    TextView problem = text(box, "", 14);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle("Выбрано: " + adapter.selected().size())
            .setView(scroll(box))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Выполнить", null)
            .create();
    d.setOnShowListener(
        v ->
            d.getButton(-1)
                .setOnClickListener(
                    w -> {
                      int idx = op.getSelectedItemPosition();
                      if (idx >= 3 && (tag.length() == 0 || tag.length() > 100)) {
                        problem.setText("Тег должен содержать от 1 до 100 символов");
                        return;
                      }
                      BulkInput input = new BulkInput();
                      input.publicIds = adapter.selected();
                      input.operation = operations[idx];
                      if (idx == 2)
                        input.status = UiText.STATUSES[status.getSelectedItemPosition()];
                      if (idx >= 3) input.tag = tag.getText().toString().trim();
                      d.getButton(-1).setEnabled(false);
                      request(
                          api.bulk(input),
                          results -> {
                            d.dismiss();
                            int ok = 0;
                            StringBuilder details = new StringBuilder();
                            for (BulkResult result : results) {
                              if ("SUCCESS".equals(result.result)) ok++;
                              else
                                details
                                    .append(result.publicId)
                                    .append(": ")
                                    .append(result.message)
                                    .append("\n");
                            }
                            adapter.clearSelection();
                            load();
                            info(
                                "Успешно: "
                                    + ok
                                    + "\nОшибок: "
                                    + (results.size() - ok)
                                    + "\n"
                                    + details);
                          },
                          msg -> {
                            problem.setText(msg);
                            d.getButton(-1).setEnabled(true);
                          });
                    }));
    d.show();
  }

  private void export(Uri uri) {
    request(
        api.exportCsv(query(false)),
        body -> {
          if (body == null) {
            error("Пустой ответ экспорта");
            return;
          }
          busy(true);
          io.execute(
              () -> {
                try (body) {
                  FileTransferUtil.writeResponse(this, uri, body);
                  runOnUiThread(
                      () -> {
                        if (!isDestroyed()) {
                          busy(false);
                          info("CSV сохранён в выбранный файл");
                        }
                      });
                } catch (IOException e) {
                  runOnUiThread(
                      () -> {
                        if (!isDestroyed()) {
                          busy(false);
                          error("Не удалось сохранить CSV. Проверьте доступ к файлу.");
                        }
                      });
                }
              });
        });
  }

  private void preview(Uri uri) {
    busy(true);
    io.execute(
        () -> {
          try {
            File file = FileTransferUtil.copyCsvToCache(this, uri);
            runOnUiThread(
                () -> {
                  if (isDestroyed()) {
                    file.delete();
                    return;
                  }
                  MultipartBody.Part part =
                      MultipartBody.Part.createFormData(
                          "file",
                          "requests.csv",
                          RequestBody.create(MediaType.parse("text/csv"), file));
                  request(
                      api.previewImport(part),
                      preview -> {
                        file.delete();
                        showPreview(preview);
                      },
                      msg -> {
                        file.delete();
                        error(msg);
                      });
                });
          } catch (IOException e) {
            runOnUiThread(
                () -> {
                  if (!isDestroyed()) {
                    busy(false);
                    error(e.getMessage());
                  }
                });
          }
        });
  }

  private void showPreview(ImportPreview p) {
    LinearLayout box = dialogForm();
    text(box, "Корректных строк: " + p.validCount + "\nОшибок: " + p.errorCount, 20);
    for (ImportError e : p.errors) text(box, "Строка " + e.line + ": " + e.message, 14);
    Spinner mode =
        spinner(
            box,
            "Режим",
            Arrays.asList("Только новые (NEW_ONLY)", "Добавить и обновить (UPSERT)"),
            0);
    AlertDialog.Builder builder =
        new AlertDialog.Builder(this)
            .setTitle("Предпросмотр CSV")
            .setView(scroll(box))
            .setNegativeButton("Закрыть", null);
    if (p.errorCount == 0 && p.validCount > 0)
      builder.setPositiveButton(
          "Импортировать",
          (d, w) ->
              request(
                  api.applyImport(
                      new ImportInput(
                          p.previewId,
                          mode.getSelectedItemPosition() == 0 ? "NEW_ONLY" : "UPSERT")),
                  result -> {
                    page = 0;
                    load();
                    info(
                        "Создано: "
                            + result.created
                            + "\nОбновлено: "
                            + result.updated
                            + "\nПропущено: "
                            + result.skipped);
                  }));
    else text(box, "Импорт недоступен: исправьте ошибки в файле и выберите его заново.", 16);
    builder.show();
  }
}
