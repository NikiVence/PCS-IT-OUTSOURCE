package ru.mirea.itoutsource.android.security;

import ru.mirea.itoutsource.android.model.ApiModels;

/**
 * Единственный владелец сессионного состояния Android-клиента.
 *
 * <p>Access JWT остаётся только в памяти процесса. Долгоживущий refresh token хранится только в
 * зашифрованном виде через Android Keystore.
 */
public final class SessionManager {
  private final TokenStorage store;
  private volatile String accessToken;
  private volatile ApiModels.CurrentUser user;
  private final Object refreshLock = new Object();

  public SessionManager(TokenStorage store) {
    this.store = store;
  }

  /** Применяет результат login/refresh и атомарно обновляет локальную сессию. */
  public void apply(ApiModels.AuthResponse response) {
    synchronized (refreshLock) {
      if (response == null) {
        return;
      }
      if (response.refreshToken != null && !response.refreshToken.trim().isEmpty()) {
        store.save(response.refreshToken);
      }
      accessToken = response.accessToken;
      user = response.user;
    }
  }

  public String accessToken() {
    return accessToken;
  }

  public String refreshToken() {
    return store.load();
  }

  public ApiModels.CurrentUser user() {
    return user;
  }

  /** Обновляет только профиль после /auth/me, не касаясь токенов. */
  public void setUser(ApiModels.CurrentUser user) {
    this.user = user;
  }

  public Object refreshLock() {
    return refreshLock;
  }

  public boolean hasRefreshToken() {
    String token = refreshToken();
    return token != null && !token.trim().isEmpty();
  }

  public boolean hasAccessToken() {
    return accessToken != null && !accessToken.trim().isEmpty();
  }

  public void clear() {
    synchronized (refreshLock) {
      accessToken = null;
      user = null;
      store.clear();
    }
  }
}
