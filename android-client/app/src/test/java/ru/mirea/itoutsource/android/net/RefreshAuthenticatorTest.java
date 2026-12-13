package ru.mirea.itoutsource.android.net;

import static org.junit.Assert.*;

import java.util.concurrent.*;
import okhttp3.*;
import okhttp3.mockwebserver.*;
import org.junit.*;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.security.*;

public class RefreshAuthenticatorTest {
  private MockWebServer server;
  private SessionManager session;
  private OkHttpClient client;

  private static class MemoryStore implements TokenStorage {
    private String value;

    public synchronized void save(String s) {
      value = s;
    }

    public synchronized String load() {
      return value;
    }

    public synchronized void clear() {
      value = null;
    }
  }

  @Before
  public void setup() throws Exception {
    server = new MockWebServer();
    server.start();
    session = new SessionManager(new MemoryStore());
    AuthResponse initial = new AuthResponse();
    initial.accessToken = "old-synthetic";
    initial.refreshToken = "refresh-synthetic";
    session.apply(initial);
    ItOutsourceApi api =
        new Retrofit.Builder()
            .baseUrl(server.url("/api/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ItOutsourceApi.class);
    client =
        new OkHttpClient.Builder()
            .addInterceptor(new AuthInterceptor(session))
            .authenticator(new RefreshAuthenticator(session, api))
            .build();
  }

  @After
  public void close() throws Exception {
    server.shutdown();
    client.dispatcher().executorService().shutdown();
    client.connectionPool().evictAll();
  }

  @Test
  public void refreshesAndRetriesOnlyOnce() throws Exception {
    server.enqueue(new MockResponse().setResponseCode(401));
    server.enqueue(
        new MockResponse()
            .setBody("{\"accessToken\":\"new-synthetic\",\"refreshToken\":\"rotated-synthetic\"}"));
    server.enqueue(new MockResponse().setResponseCode(401));
    try (Response r =
        client.newCall(new Request.Builder().url(server.url("/api/requests")).build()).execute()) {
      assertEquals(401, r.code());
    }
    assertEquals(3, server.getRequestCount());
    assertEquals("Bearer old-synthetic", server.takeRequest().getHeader("Authorization"));
    assertEquals("/api/auth/refresh", server.takeRequest().getPath());
    assertEquals("Bearer new-synthetic", server.takeRequest().getHeader("Authorization"));
    assertEquals("rotated-synthetic", session.refreshToken());
  }

  @Test
  public void failedRefreshClearsLocalSession() throws Exception {
    server.enqueue(new MockResponse().setResponseCode(401));
    server.enqueue(new MockResponse().setResponseCode(401));
    try (Response r =
        client.newCall(new Request.Builder().url(server.url("/api/requests")).build()).execute()) {
      assertEquals(401, r.code());
    }
    assertFalse(session.hasRefreshToken());
    assertFalse(session.hasAccessToken());
  }

  @Test
  public void parallelUnauthorizedRequestsRotateRefreshOnlyOnce() throws Exception {
    java.util.concurrent.atomic.AtomicInteger rotations =
        new java.util.concurrent.atomic.AtomicInteger();
    CountDownLatch bothUnauthorized = new CountDownLatch(2);
    server.setDispatcher(
        new okhttp3.mockwebserver.Dispatcher() {
          @Override
          public MockResponse dispatch(RecordedRequest req) throws InterruptedException {
            if (req.getPath().equals("/api/auth/refresh")) {
              rotations.incrementAndGet();
              return new MockResponse()
                  .setBody(
                      "{\"accessToken\":\"new-synthetic\",\"refreshToken\":\"rotated-synthetic\"}");
            }
            if ("Bearer old-synthetic".equals(req.getHeader("Authorization"))) {
              bothUnauthorized.countDown();
              assertTrue(bothUnauthorized.await(5, TimeUnit.SECONDS));
              return new MockResponse().setResponseCode(401);
            }
            return new MockResponse().setBody("ok");
          }
        });
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Callable<Integer> call =
          () -> {
            try (Response response =
                client
                    .newCall(new Request.Builder().url(server.url("/api/requests")).build())
                    .execute()) {
              return response.code();
            }
          };
      Future<Integer> a = pool.submit(call), b = pool.submit(call);
      assertEquals(Integer.valueOf(200), a.get(10, TimeUnit.SECONDS));
      assertEquals(Integer.valueOf(200), b.get(10, TimeUnit.SECONDS));
      assertEquals(1, rotations.get());
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  public void publicLoginHasCorrelationButNoBearer() throws Exception {
    server.enqueue(new MockResponse().setBody("{}"));
    try (Response r =
        client
            .newCall(
                new Request.Builder()
                    .url(server.url("/api/auth/login"))
                    .post(RequestBody.create(MediaType.parse("application/json"), "{}"))
                    .build())
            .execute()) {
      assertEquals(200, r.code());
    }
    RecordedRequest request = server.takeRequest();
    assertNull(request.getHeader("Authorization"));
    assertNotNull(request.getHeader("X-Correlation-ID"));
  }
}
