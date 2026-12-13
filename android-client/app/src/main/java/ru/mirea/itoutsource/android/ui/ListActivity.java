package ru.mirea.itoutsource.android.ui;

import android.text.*;
import android.widget.*;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import ru.mirea.itoutsource.android.R;

public abstract class ListActivity extends BaseActivity {
  protected RecyclerView list;
  protected SwipeRefreshLayout swipe;
  protected EditText search;
  protected LinearLayout actions;
  protected TextView listInfo;
  protected Button previous, next;
  protected int page = 0;

  protected void setup(String title) {
    page(title, R.layout.activity_list);
    list = findViewById(R.id.list);
    list.setLayoutManager(new LinearLayoutManager(this));
    swipe = findViewById(R.id.swipe);
    search = findViewById(R.id.search);
    actions = findViewById(R.id.actions);
    listInfo = findViewById(R.id.list_info);
    previous = findViewById(R.id.previous);
    next = findViewById(R.id.next);
    swipe.setOnRefreshListener(
        () -> {
          page = 0;
          load();
        });
    previous.setOnClickListener(
        v -> {
          if (page > 0) {
            page--;
            load();
          }
        });
    next.setOnClickListener(
        v -> {
          page++;
          load();
        });
    search.setOnEditorActionListener(
        (v, a, event) -> {
          page = 0;
          load();
          return true;
        });
    search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    button(
        actions,
        "Найти",
        () -> {
          page = 0;
          load();
        });
  }

  protected abstract void load();

  protected void loaded(long total, int pages, int count) {
    swipe.setRefreshing(false);
    listInfo.setText(
        total == 0
            ? "Нет записей. Измените фильтры или добавьте данные."
            : "Всего: " + total + " · Страница " + (page + 1) + " / " + Math.max(1, pages));
    previous.setEnabled(page > 0);
    next.setEnabled(page + 1 < pages);
  }

  protected void loadError(String msg) {
    swipe.setRefreshing(false);
    error(msg);
  }
}
