package ru.mirea.itoutsource.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import java.util.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.util.*;

public final class RequestDetailActivity extends BaseActivity {
  private String id;
  private RequestItem item;
  private LinearLayout notes;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!requireSession()) return;
    id = getIntent().getStringExtra("id");
    if (id == null) {
      finish();
      return;
    }
    form("Карточка заявки");
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (id != null) load();
  }

  private void load() {
    request(
        api.request(id),
        i -> {
          item = i;
          fields.removeAllViews();
          text(fields, "№" + i.requestNumber + " · " + i.title, 25);
          text(fields, i.description, 18);
          text(
              fields,
              "Категория: "
                  + i.categoryName
                  + "\nСтатус: "
                  + UiText.status(i.status)
                  + "\nПриоритет: "
                  + UiText.priority(i.priority)
                  + "\nКлиент: "
                  + UiText.text(i.clientId)
                  + "\nИсполнитель: "
                  + UiText.text(i.executorId)
                  + "\nПринята: "
                  + UiText.date(i.takenAt)
                  + "\nЗакрыта: "
                  + UiText.date(i.closedAt)
                  + "\nОценка: "
                  + UiText.text(i.rating)
                  + "\nЧисловой показатель: "
                  + UiText.text(i.numericIndicator)
                  + "\nЛогический показатель: "
                  + (i.booleanIndicator == null ? "Не задан" : i.booleanIndicator ? "Да" : "Нет")
                  + "\nВычисляемый показатель: "
                  + UiText.text(i.computedIndicator)
                  + "\nТеги: "
                  + String.join(", ", i.tags == null ? Collections.emptySet() : i.tags)
                  + "\nСоздана: "
                  + UiText.date(i.createdAt)
                  + "\nИзменена: "
                  + UiText.date(i.updatedAt)
                  + "\nВерсия: "
                  + i.version
                  + "\nВ архиве: "
                  + (i.archived ? "Да" : "Нет"),
              16);
          button(fields, "Обновить", this::load);
          if (RequestPermissions.canEdit(session.user(), i)) {
            if (!i.archived)
              button(
                  fields,
                  "Редактировать",
                  () ->
                      startActivity(
                          new Intent(this, RequestEditActivity.class).putExtra("id", id)));
            if (i.archived)
              button(
                  fields,
                  "Восстановить",
                  () ->
                      confirm(
                          "Восстановить заявку из архива?",
                          () -> request(api.restoreRequest(id), v -> load())));
            else
              button(
                  fields,
                  "В архив",
                  () ->
                      confirm(
                          "Переместить заявку в архив?",
                          () -> request(api.archiveRequest(id), v -> load())));
          }
          if (i.archived && session.user().isAdmin())
            button(
                fields,
                "Удалить навсегда",
                () ->
                    confirm(
                        "Удалить заявку навсегда? Для этого в ней не должно быть заметок.",
                        () -> request(api.deleteRequest(id), v -> finish())));
          text(fields, "Заметки", 24);
          button(fields, "Добавить заметку", () -> editNote(null));
          notes = new LinearLayout(this);
          notes.setOrientation(LinearLayout.VERTICAL);
          fields.addView(notes);
          loadNotes();
        });
  }

  private void loadNotes() {
    request(
        api.notes(id),
        values -> {
          notes.removeAllViews();
          if (values.isEmpty()) text(notes, "Пока нет заметок", 16);
          for (Note n : values) {
            text(
                notes,
                (n.pinned ? "📌 " : "") + n.authorName + " · " + UiText.date(n.createdAt),
                14);
            text(notes, n.text, 18);
            if (session.user().isAdmin() || Objects.equals(n.authorId, session.user().id)) {
              button(notes, "Редактировать заметку", () -> editNote(n));
              button(
                  notes,
                  "Удалить заметку",
                  () ->
                      confirm(
                          "Удалить заметку?",
                          () -> request(api.deleteNote(id, n.id), v -> loadNotes())));
            }
            button(
                notes,
                n.pinned ? "Открепить" : "Закрепить",
                () ->
                    request(
                        n.pinned ? api.unpinNote(id, n.id) : api.pinNote(id, n.id),
                        v -> loadNotes()));
          }
        });
  }

  private void editNote(Note note) {
    LinearLayout box = dialogForm();
    EditText value =
        input(
            box,
            "Текст заметки",
            note == null ? null : note.text,
            android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    TextView problem = text(box, "", 14);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(note == null ? "Новая заметка" : "Редактирование")
            .setView(scroll(box))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create();
    d.setOnShowListener(
        v ->
            d.getButton(-1)
                .setOnClickListener(
                    w -> {
                      String t = value.getText().toString().trim();
                      if (t.isEmpty() || t.length() > 10000) {
                        problem.setText("Текст: от 1 до 10000 символов");
                        return;
                      }
                      d.getButton(-1).setEnabled(false);
                      request(
                          note == null
                              ? api.createNote(id, new TextInput(t))
                              : api.updateNote(id, note.id, new TextInput(t)),
                          n -> {
                            d.dismiss();
                            loadNotes();
                          },
                          msg -> {
                            problem.setText(msg);
                            d.getButton(-1).setEnabled(true);
                          });
                    }));
    d.show();
  }
}
