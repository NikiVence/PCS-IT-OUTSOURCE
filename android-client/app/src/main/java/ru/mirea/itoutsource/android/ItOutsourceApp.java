package ru.mirea.itoutsource.android;

import android.app.Application;
import ru.mirea.itoutsource.android.net.ApiProvider;

public final class ItOutsourceApp extends Application {
  private ApiProvider api;

  @Override
  public void onCreate() {
    super.onCreate();
    api = new ApiProvider(this, BuildConfig.API_BASE_URL);
  }

  public ApiProvider api() {
    return api;
  }
}
