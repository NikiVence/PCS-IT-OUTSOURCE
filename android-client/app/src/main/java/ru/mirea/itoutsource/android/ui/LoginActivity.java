package ru.mirea.itoutsource.android.ui;

import android.os.Bundle;
import android.widget.*;
import ru.mirea.itoutsource.android.R;
import ru.mirea.itoutsource.android.model.ApiModels.*;

public final class LoginActivity extends BaseActivity {
  private Button login;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    page("Вход", R.layout.activity_login);
    toolbar.setNavigationIcon(null);
    login = findViewById(R.id.login);
    EditText username = findViewById(R.id.username), password = findViewById(R.id.password);
    login.setOnClickListener(
        v -> {
          String u = username.getText().toString().trim(), p = password.getText().toString();
          if (u.isEmpty() || p.isEmpty()) {
            error("Введите логин и пароль");
            return;
          }
          login.setEnabled(false);
          password.setText("");
          request(
              provider.publicApi().login(new LoginRequest(u, p)),
              auth -> {
                session.apply(auth);
                enter();
              },
              msg -> {
                error(msg);
                login.setEnabled(true);
              });
        });
    if (session.hasAccessToken()) {
      enter();
    } else if (session.hasRefreshToken()) {
      login.setEnabled(false);
      request(
          provider.publicApi().refresh(new RefreshRequest(session.refreshToken())),
          auth -> {
            session.apply(auth);
            enter();
          },
          msg -> {
            session.clear();
            error(msg);
            login.setEnabled(true);
          });
    }
  }

  private void enter() {
    open(MainActivity.class);
    finish();
  }
}
