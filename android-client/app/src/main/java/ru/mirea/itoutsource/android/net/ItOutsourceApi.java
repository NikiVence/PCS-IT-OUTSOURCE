package ru.mirea.itoutsource.android.net;

import java.util.*;
import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;
import ru.mirea.itoutsource.android.model.ApiModels.*;

public interface ItOutsourceApi {
  @POST("auth/login")
  Call<AuthResponse> login(@Body LoginRequest body);

  @POST("auth/refresh")
  Call<AuthResponse> refresh(@Body RefreshRequest body);

  @POST("auth/logout")
  Call<Void> logout();

  @GET("auth/me")
  Call<CurrentUser> me();

  @POST("auth/change-password")
  Call<AuthResponse> changePassword(@Body PasswordRequest body);

  @GET("analytics/summary")
  Call<Summary> summary();

  @GET("categories")
  Call<List<Category>> categories();

  @POST("categories")
  Call<Category> createCategory(@Body CategoryInput body);

  @PUT("categories/{id}")
  Call<Category> updateCategory(@Path("id") long id, @Body CategoryInput body);

  @PATCH("categories/{id}/activate")
  Call<Category> activateCategory(@Path("id") long id);

  @PATCH("categories/{id}/deactivate")
  Call<Category> deactivateCategory(@Path("id") long id);

  @GET("requests")
  Call<RequestPage> requests(@QueryMap Map<String, String> query);

  @GET("requests/{id}")
  Call<RequestItem> request(@Path("id") String id);

  @POST("requests")
  Call<RequestItem> createRequest(@Body RequestInput body);

  @PUT("requests/{id}")
  Call<RequestItem> updateRequest(@Path("id") String id, @Body RequestInput body);

  @DELETE("requests/{id}")
  Call<Void> archiveRequest(@Path("id") String id);

  @PATCH("requests/{id}/restore")
  Call<RequestItem> restoreRequest(@Path("id") String id);

  @DELETE("requests/{id}/permanent")
  Call<Void> deleteRequest(@Path("id") String id);

  @GET("requests/{id}/notes")
  Call<List<Note>> notes(@Path("id") String id);

  @POST("requests/{id}/notes")
  Call<Note> createNote(@Path("id") String id, @Body TextInput body);

  @PUT("requests/{id}/notes/{note}")
  Call<Note> updateNote(@Path("id") String id, @Path("note") long note, @Body TextInput body);

  @DELETE("requests/{id}/notes/{note}")
  Call<Void> deleteNote(@Path("id") String id, @Path("note") long note);

  @PATCH("requests/{id}/notes/{note}/pin")
  Call<Note> pinNote(@Path("id") String id, @Path("note") long note);

  @PATCH("requests/{id}/notes/{note}/unpin")
  Call<Note> unpinNote(@Path("id") String id, @Path("note") long note);

  @GET("requests/{id}/tags")
  Call<Set<String>> tags(@Path("id") String id);

  @POST("requests/{id}/tags")
  Call<Set<String>> addTag(@Path("id") String id, @Body TagInput body);

  @DELETE("requests/{id}/tags/{tag}")
  Call<Set<String>> deleteTag(@Path("id") String id, @Path("tag") String tag);

  @POST("requests/bulk")
  Call<List<BulkResult>> bulk(@Body BulkInput body);

  @Streaming
  @GET("requests/export.csv")
  Call<ResponseBody> exportCsv(@QueryMap Map<String, String> query);

  @Multipart
  @POST("requests/import/preview")
  Call<ImportPreview> previewImport(@Part MultipartBody.Part file);

  @POST("requests/import/apply")
  Call<ImportResult> applyImport(@Body ImportInput body);

  @GET("admin/users")
  Call<UserPage> users(@Query("page") int page, @Query("size") int size);

  @POST("admin/users")
  Call<CurrentUser> createUser(@Body UserInput body);

  @PUT("admin/users/{id}")
  Call<CurrentUser> updateUser(@Path("id") int id, @Body UserInput body);

  @POST("admin/users/{id}/reset-password")
  Call<Void> resetPassword(@Path("id") int id, @Body ResetPassword body);

  @GET("admin/audit")
  Call<AuditPage> audit(@QueryMap Map<String, String> query);
}
