package ru.mirea.itoutsource.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.gson.Gson;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import retrofit2.*;
import ru.mirea.itoutsource.android.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.net.*;
import ru.mirea.itoutsource.android.security.SessionManager;
import ru.mirea.itoutsource.android.util.PasswordPolicy;

public abstract class BaseActivity extends AppCompatActivity {
  protected ApiProvider provider;
  protected ItOutsourceApi api;
  protected SessionManager session;
  protected MaterialToolbar toolbar;
  protected LinearLayout fields;
  private final List<Call<?>> calls = new ArrayList<>();
  protected final ExecutorService io = Executors.newSingleThreadExecutor();
  private int pending = 0;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    provider = ((ItOutsourceApp) getApplication()).api();
    api = provider.secureApi();
    session = provider.session();
    setContentView(R.layout.activity_base);
    toolbar = findViewById(R.id.toolbar);
    ViewCompat.setOnApplyWindowInsetsListener(
        findViewById(android.R.id.content),
        (v, i) -> {
          androidx.core.graphics.Insets in = i.getInsets(WindowInsetsCompat.Type.systemBars());
          v.setPadding(in.left, in.top, in.right, in.bottom);
          return i;
        });
    toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
    toolbar.setNavigationOnClickListener(v -> finish());
  }

  protected boolean requireSession() {
    if (!session.hasAccessToken()) {
      loginScreen();
      return false;
    }
    return true;
  }

  protected boolean adminOnly() {
    if (!requireSession()) return false;
    if (session.user() == null || !session.user().isAdmin()) {
      error("Раздел доступен только администратору");
      finish();
      return false;
    }
    return true;
  }

  protected void page(String title, int layout) {
    toolbar.setTitle(title);
    getLayoutInflater().inflate(layout, (android.view.ViewGroup) findViewById(R.id.content), true);
  }

  protected void form(String title) {
    page(title, R.layout.activity_form);
    fields = findViewById(R.id.fields);
  }

  protected void loginScreen() {
    startActivity(
        new Intent(this, LoginActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    finish();
  }

  protected void open(Class<?> type) {
    startActivity(new Intent(this, type));
  }

  protected void busy(boolean b) {
    findViewById(R.id.progress).setVisibility(b ? View.VISIBLE : View.GONE);
  }

  protected void error(String s) {
    TextView v = findViewById(R.id.message);
    v.setText(s);
    v.setVisibility(View.VISIBLE);
  }

  protected void clearError() {
    findViewById(R.id.message).setVisibility(View.GONE);
  }

  protected void info(String s) {
    new AlertDialog.Builder(this).setMessage(s).setPositiveButton("Понятно", null).show();
  }

  protected void confirm(String s, Runnable action) {
    new AlertDialog.Builder(this)
        .setMessage(s)
        .setNegativeButton("Отмена", null)
        .setPositiveButton("Подтвердить", (d, w) -> action.run())
        .show();
  }

  protected <T> void request(Call<T> call, Consumer<T> success) {
    request(call, success, null);
  }

  protected <T> void request(Call<T> call, Consumer<T> success, Consumer<String> failure) {
    clearError();
    calls.add(call);
    pending++;
    busy(true);
    call.enqueue(
        new Callback<T>() {
          private void done() {
            calls.remove(call);
            pending = Math.max(0, pending - 1);
            busy(pending > 0);
          }

          @Override
          public void onResponse(Call<T> c, Response<T> response) {
            if (isDestroyed() || isFinishing()) {
              closeBody(response.body());
              return;
            }
            done();
            if (response.isSuccessful()) {
              success.accept(response.body());
              return;
            }
            String msg = serverError(response);
            if (response.code() == 401 && !(BaseActivity.this instanceof LoginActivity)) {
              session.clear();
              loginScreen();
              return;
            }
            if (failure != null) failure.accept(msg);
            else error(msg);
          }

          @Override
          public void onFailure(Call<T> c, Throwable t) {
            if (isDestroyed() || isFinishing()) return;
            done();
            if (!c.isCanceled()) {
              String msg = "Нет связи с сервером. Проверьте Docker, адрес API и подключение.";
              if (failure != null) failure.accept(msg);
              else error(msg);
            }
          }
        });
  }

  private static void closeBody(Object body) {
    if (body instanceof okhttp3.ResponseBody) ((okhttp3.ResponseBody) body).close();
  }

  protected String serverError(Response<?> response) {
    try (okhttp3.ResponseBody body = response.errorBody()) {
      if (body != null) {
        ApiError e = new Gson().fromJson(body.string(), ApiError.class);
        if (e != null && e.message != null) return e.message;
      }
    } catch (IOException | com.google.gson.JsonParseException e) {
      /* HTTP code still gives useful feedback. */
    }
    switch (response.code()) {
      case 401:
        return "Неверный логин или пароль / сессия завершена";
      case 403:
        return "Недостаточно прав. Если пароль временный — смените его в главном меню.";
      case 409:
        return "Данные изменились. Обновите экран и повторите действие.";
      case 429:
        return "Слишком много попыток. Подождите 5 минут.";
      default:
        return "Ошибка сервера: HTTP " + response.code();
    }
  }

  protected TextView text(LinearLayout box, String value, int size) {
    TextView v = new TextView(this);
    v.setText(value);
    v.setTextSize(size);
    v.setPadding(0, dp(12), 0, dp(12));
    box.addView(v);
    return v;
  }

  protected EditText input(LinearLayout box, String label, String value, int type) {
    text(box, label, 14);
    EditText v = new EditText(this);
    v.setHint(label);
    v.setText(value == null ? "" : value);
    v.setInputType(type);
    v.setMinHeight(dp(52));
    box.addView(v);
    if ((type & InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0) v.setSaveEnabled(false);
    return v;
  }

  protected EditText input(LinearLayout box, String label, String value) {
    return input(
        box, label, value, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
  }

  protected Button button(LinearLayout box, String label, Runnable action) {
    com.google.android.material.button.MaterialButton v =
        new com.google.android.material.button.MaterialButton(this);
    v.setText(label);
    box.addView(v);
    v.setOnClickListener(w -> action.run());
    return v;
  }

  protected Spinner spinner(LinearLayout box, String label, List<?> values, int selected) {
    text(box, label, 14);
    Spinner v = new Spinner(this);
    ArrayAdapter<Object> a =
        new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, new ArrayList<Object>(values));
    a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    v.setAdapter(a);
    v.setSelection(Math.max(0, selected));
    v.setMinimumHeight(dp(52));
    box.addView(v);
    return v;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  protected LinearLayout dialogForm() {
    LinearLayout b = new LinearLayout(this);
    b.setOrientation(LinearLayout.VERTICAL);
    b.setPadding(dp(20), dp(12), dp(20), dp(12));
    return b;
  }

  protected ScrollView scroll(LinearLayout box) {
    ScrollView s = new ScrollView(this);
    s.addView(box);
    return s;
  }

  protected void passwordDialog(boolean forced, Runnable after) {
    LinearLayout box =
        (LinearLayout) getLayoutInflater().inflate(R.layout.dialog_change_password, null);
    EditText old = box.findViewById(R.id.currentPassword),
        next = box.findViewById(R.id.newPassword),
        repeat = box.findViewById(R.id.confirmPassword);
    TextView problem = box.findViewById(R.id.dialogError);
    problem.setVisibility(View.VISIBLE);
    if (forced) text(box, "Временный пароль необходимо сменить до начала работы.", 16);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle("Смена пароля")
            .setView(scroll(box))
            .setCancelable(!forced)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton(
                forced ? "Выйти" : "Отмена",
                (x, w) -> {
                  if (forced) logout();
                })
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      String p = next.getText().toString();
                      String e = PasswordPolicy.error(p);
                      if (old.length() == 0) e = "Введите текущий пароль";
                      if (!p.equals(repeat.getText().toString())) e = "Пароли не совпадают";
                      if (e != null) {
                        problem.setText(e);
                        return;
                      }
                      d.getButton(-1).setEnabled(false);
                      request(
                          api.changePassword(new PasswordRequest(old.getText().toString(), p)),
                          auth -> {
                            session.apply(auth);
                            old.setText("");
                            next.setText("");
                            repeat.setText("");
                            d.dismiss();
                            after.run();
                          },
                          msg -> {
                            problem.setText(msg);
                            d.getButton(-1).setEnabled(true);
                          });
                    }));
    d.show();
  }

  protected void logout() {
    request(
        api.logout(),
        v -> {
          session.clear();
          loginScreen();
        },
        msg -> {
          session.clear();
          loginScreen();
        });
  }

  @Override
  protected void onDestroy() {
    for (Call<?> call : new ArrayList<>(calls)) call.cancel();
    io.shutdownNow();
    super.onDestroy();
  }
}
