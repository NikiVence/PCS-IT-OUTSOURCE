package ru.mirea.itoutsource.android;

import static org.junit.Assert.*;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.math.BigDecimal;
import java.util.*;
import okhttp3.*;
import org.junit.*;
import org.junit.runner.RunWith;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.net.*;
import ru.mirea.itoutsource.android.security.*;

/** Opt-in live checks. Credentials come from runner arguments, never from source. */
@RunWith(AndroidJUnit4.class)
public class BackendIntegrationTest {
  private ItOutsourceApi api, publicApi;
  private SessionManager session;

  private static class MemoryStore implements TokenStorage {
    String value;

    public void save(String s) {
      value = s;
    }

    public String load() {
      return value;
    }

    public void clear() {
      value = null;
    }
  }

  private static <T> T ok(Call<T> call) throws Exception {
    retrofit2.Response<T> r = call.execute();
    assertTrue("HTTP " + r.code(), r.isSuccessful());
    return r.body();
  }

  @Before
  public void setup() throws Exception {
    String username = InstrumentationRegistry.getArguments().getString("username");
    String password = InstrumentationRegistry.getArguments().getString("password");
    Assume.assumeTrue(
        "Supply ephemeral/local credentials through instrumentation arguments",
        username != null && password != null);
    session = new SessionManager(new MemoryStore());
    publicApi =
        new Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ItOutsourceApi.class);
    OkHttpClient client =
        new OkHttpClient.Builder()
            .addInterceptor(new AuthInterceptor(session))
            .authenticator(new RefreshAuthenticator(session, publicApi))
            .build();
    api =
        new Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ItOutsourceApi.class);
    session.apply(ok(publicApi.login(new LoginRequest(username, password))));
    assertTrue(session.user().isAdmin());
  }

  @Test
  public void requestsNotesBulkCsvAnalyticsAndAuditWorkTogether() throws Exception {
    String prefix = "kr4-qa-" + UUID.randomUUID().toString().substring(0, 8);
    Category category = ok(api.createCategory(new CategoryInput(prefix, "Android QA " + prefix)));
    List<String> ids = new ArrayList<>();
    try {
      Category renamed =
          ok(api.updateCategory(category.id, new CategoryInput(prefix, "QA category updated")));
      assertEquals("QA category updated", renamed.name);
      RequestInput input = new RequestInput();
      input.title = prefix + " request";
      input.description = "Synthetic Android integration check";
      input.categoryId = category.id;
      input.priority = "MEDIUM";
      input.numericIndicator = new BigDecimal("125.50");
      input.booleanIndicator = true;
      input.tags = new LinkedHashSet<>(Arrays.asList("android-qa"));
      RequestItem item = ok(api.createRequest(input));
      ids.add(item.publicId);
      assertNotNull(item.version);
      input.status = "IN_PROGRESS";
      input.version = item.version;
      item = ok(api.updateRequest(item.publicId, input));
      assertEquals("IN_PROGRESS", item.status);
      RequestInput stale = input;
      assertEquals(409, api.updateRequest(item.publicId, stale).execute().code());
      Note note = ok(api.createNote(item.publicId, new TextInput("QA note")));
      assertTrue(ok(api.pinNote(item.publicId, note.id)).pinned);
      assertEquals(
          "QA edited", ok(api.updateNote(item.publicId, note.id, new TextInput("QA edited"))).text);
      assertEquals(1, ok(api.notes(item.publicId)).size());
      ok(api.deleteNote(item.publicId, note.id));
      BulkInput bulk = new BulkInput();
      bulk.publicIds = Collections.singletonList(item.publicId);
      bulk.operation = "ADD_TAG";
      bulk.tag = "batch-qa";
      assertEquals("SUCCESS", ok(api.bulk(bulk)).get(0).result);
      Map<String, String> query = new LinkedHashMap<>();
      query.put("search", prefix);
      query.put("categoryId", category.id.toString());
      query.put("booleanIndicator", "true");
      query.put("numericIndicator", "100");
      query.put("numericOp", "GT");
      query.put("tag", "batch-qa");
      query.put("page", "0");
      query.put("size", "1");
      RequestPage page = ok(api.requests(query));
      assertEquals(1, page.totalElements);
      assertEquals(1, page.items.size());
      try (ResponseBody csv = ok(api.exportCsv(query))) {
        assertTrue(csv.string().contains(prefix));
      }
      bulk.operation = "ARCHIVE";
      ok(api.bulk(bulk));
      assertTrue(ok(api.request(item.publicId)).archived);
      ok(api.restoreRequest(item.publicId));
      assertFalse(ok(api.request(item.publicId)).archived);
      String csv =
          "externalCode,title,description,category,status,priority,numericIndicator,booleanIndicator,tags\n"
              + prefix
              + "-csv,"
              + prefix
              + " imported,CSV Android check,"
              + prefix
              + ",NEW,LOW,10.25,true,qa\n";
      ImportPreview preview =
          ok(
              api.previewImport(
                  MultipartBody.Part.createFormData(
                      "file", "qa.csv", RequestBody.create(MediaType.parse("text/csv"), csv))));
      assertEquals(0, preview.errorCount);
      assertEquals(1, preview.validCount);
      assertEquals(1, ok(api.applyImport(new ImportInput(preview.previewId, "NEW_ONLY"))).created);
      RequestPage imported =
          ok(api.requests(Collections.singletonMap("search", prefix + " imported")));
      assertEquals(1, imported.items.size());
      ids.add(imported.items.get(0).publicId);
      assertTrue(ok(api.summary()).total >= 2);
      assertFalse(ok(api.audit(Collections.singletonMap("search", ""))).content.isEmpty());
      AuthResponse renewed = ok(publicApi.refresh(new RefreshRequest(session.refreshToken())));
      session.apply(renewed);
      assertEquals("ADMIN", ok(api.me()).role);
    } finally {
      for (String id : ids) {
        ok(api.archiveRequest(id));
        ok(api.deleteRequest(id));
      }
      ok(api.deactivateCategory(category.id));
      ok(api.logout());
      session.clear();
    }
  }

  @Test
  public void temporaryPasswordAndRoleRestrictionsAreEnforced() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8),
        password = UUID.randomUUID() + "#",
        next = UUID.randomUUID() + "!";
    UserInput input = new UserInput();
    input.username = "qa_" + suffix;
    input.fullName = "Android QA";
    input.email = "qa_" + suffix + "@example.invalid";
    input.role = "CLIENT";
    input.active = true;
    input.temporaryPassword = password;
    CurrentUser user = ok(api.createUser(input));
    try {
      SessionManager clientSession = new SessionManager(new MemoryStore());
      clientSession.apply(ok(publicApi.login(new LoginRequest(input.username, password))));
      assertTrue(clientSession.user().mustChangePassword);
      ItOutsourceApi clientApi =
          new Retrofit.Builder()
              .baseUrl(BuildConfig.API_BASE_URL)
              .client(
                  new OkHttpClient.Builder()
                      .addInterceptor(new AuthInterceptor(clientSession))
                      .build())
              .addConverterFactory(GsonConverterFactory.create())
              .build()
              .create(ItOutsourceApi.class);
      assertEquals(403, clientApi.categories().execute().code());
      clientSession.apply(ok(clientApi.changePassword(new PasswordRequest(password, next))));
      assertFalse(clientSession.user().mustChangePassword);
      assertNotNull(ok(clientApi.categories()));
      assertEquals(403, clientApi.users(0, 20).execute().code());
      ok(clientApi.logout());
      assertEquals(401, clientApi.me().execute().code());
      ok(api.resetPassword(user.id, new ResetPassword(UUID.randomUUID() + "!")));
    } finally {
      input.temporaryPassword = null;
      input.active = false;
      ok(api.updateUser(user.id, input));
      ok(api.logout());
    }
  }
}
