package ru.mirea.itoutsource.android.net;

import static org.junit.Assert.*;

import com.google.gson.Gson;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.*;
import org.junit.After;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ru.mirea.itoutsource.android.model.ApiModels.*;

public class ApiContractTest {
  private final MockWebServer server = new MockWebServer();

  private ItOutsourceApi api() throws Exception {
    server.start();
    return new Retrofit.Builder()
        .baseUrl(server.url("/api/"))
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ItOutsourceApi.class);
  }

  @After
  public void close() throws Exception {
    server.shutdown();
  }

  @Test
  public void nativeLoginHasCorrectJsonAndPath() throws Exception {
    ItOutsourceApi api = api();
    server.enqueue(
        new MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody(
                "{\"accessToken\":\"synthetic-access\",\"refreshToken\":\"synthetic-refresh\",\"user\":{\"id\":1,\"role\":\"ADMIN\"}}"));
    AuthResponse response =
        api.login(new LoginRequest("test-user", "not-a-real-password")).execute().body();
    RecordedRequest request = server.takeRequest(1, TimeUnit.SECONDS);
    assertEquals("/api/auth/login", request.getPath());
    assertEquals(
        "NATIVE", new Gson().fromJson(request.getBody().readUtf8(), Map.class).get("type"));
    assertTrue(response.user.isAdmin());
  }

  @Test
  public void requestPaginationUsesItemsNotContent() throws Exception {
    ItOutsourceApi api = api();
    server.enqueue(
        new MockResponse()
            .setBody(
                "{\"items\":[{\"publicId\":\"test-id\",\"version\":7,\"numericIndicator\":12.50}],\"page\":0,\"totalElements\":1,\"totalPages\":1}"));
    Map<String, String> q = new LinkedHashMap<>();
    q.put("status", "NEW");
    q.put("page", "0");
    RequestPage p = api.requests(q).execute().body();
    assertEquals(1, p.items.size());
    assertEquals(Long.valueOf(7), p.items.get(0).version);
    assertEquals("/api/requests?status=NEW&page=0", server.takeRequest().getPath());
  }

  @Test
  public void previewAppliesByOpaqueId() throws Exception {
    ItOutsourceApi api = api();
    server.enqueue(new MockResponse().setBody("{\"created\":2,\"updated\":0,\"skipped\":1}"));
    ImportResult result =
        api.applyImport(new ImportInput("opaque-preview-id", "NEW_ONLY")).execute().body();
    RecordedRequest request = server.takeRequest();
    assertEquals("/api/requests/import/apply", request.getPath());
    assertEquals(2, result.created);
    assertTrue(request.getBody().readUtf8().contains("opaque-preview-id"));
  }
}
