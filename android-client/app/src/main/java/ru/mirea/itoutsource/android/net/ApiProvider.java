package ru.mirea.itoutsource.android.net;

import android.content.Context;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ru.mirea.itoutsource.android.BuildConfig;
import ru.mirea.itoutsource.android.security.EncryptedTokenStore;
import ru.mirea.itoutsource.android.security.SessionManager;

/**
 * Создаёт public и authenticated Retrofit-клиенты приложения.
 *
 * <p>Логирование HTTP body не подключено, чтобы пароли, JWT и данные заявок не попадали в Logcat.
 * Release использует HTTPS; debug HTTP ограничен локальными адресами.
 */
public final class ApiProvider {
  private static final Set<String> DEBUG_HTTP_HOSTS =
      Collections.unmodifiableSet(
          new HashSet<>(Arrays.asList("10.0.2.2", "localhost", "127.0.0.1")));

  private final SessionManager session;
  private final ItOutsourceApi publicApi;
  private final ItOutsourceApi secureApi;

  public ApiProvider(Context context, String baseUrl) {
    String normalized = validateBaseUrl(baseUrl);

    session = new SessionManager(new EncryptedTokenStore(context.getApplicationContext()));

    OkHttpClient publicClient =
        new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(new AuthInterceptor(session))
            .build();

    publicApi =
        new Retrofit.Builder()
            .baseUrl(normalized)
            .client(publicClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ItOutsourceApi.class);

    OkHttpClient secureClient =
        new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(new AuthInterceptor(session))
            .authenticator(new RefreshAuthenticator(session, publicApi))
            .build();

    secureApi =
        new Retrofit.Builder()
            .baseUrl(normalized)
            .client(secureClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ItOutsourceApi.class);
  }

  public ItOutsourceApi publicApi() {
    return publicApi;
  }

  public ItOutsourceApi secureApi() {
    return secureApi;
  }

  public SessionManager session() {
    return session;
  }

  private static String validateBaseUrl(String value) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException("API_BASE_URL is empty");
    }

    String normalized = value.endsWith("/") ? value : value + "/";
    URI uri = URI.create(normalized);
    String scheme = uri.getScheme();
    if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
        || uri.getHost() == null
        || uri.getUserInfo() != null
        || uri.getQuery() != null
        || uri.getFragment() != null)
      throw new IllegalArgumentException(
          "API URL must be an HTTP(S) URL without credentials or query");
    String host = uri.getHost();

    if (!BuildConfig.DEBUG && !"https".equalsIgnoreCase(scheme)) {
      throw new IllegalArgumentException("Release API must use HTTPS");
    }

    if (BuildConfig.DEBUG
        && "http".equalsIgnoreCase(scheme)
        && (host == null || !DEBUG_HTTP_HOSTS.contains(host.toLowerCase(java.util.Locale.ROOT)))) {
      throw new IllegalArgumentException("Debug cleartext is limited to emulator/localhost");
    }

    return normalized;
  }
}
