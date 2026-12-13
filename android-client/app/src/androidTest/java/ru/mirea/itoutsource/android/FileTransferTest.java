package ru.mirea.itoutsource.android;

import static org.junit.Assert.*;

import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.nio.charset.StandardCharsets;
import okhttp3.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.mirea.itoutsource.android.util.FileTransferUtil;

@RunWith(AndroidJUnit4.class)
public class FileTransferTest {
  @Test
  public void readsAndWritesContentUriWithoutStoragePermission() throws Exception {
    org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 29);
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    ContentResolver resolver = context.getContentResolver();
    ContentValues values = new ContentValues();
    values.put(MediaStore.Downloads.DISPLAY_NAME, "it-outsource-qa-" + System.nanoTime() + ".csv");
    values.put(MediaStore.Downloads.MIME_TYPE, "text/csv");
    Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
    assertNotNull(uri);
    File cached = null;
    try {
      String csv = "title,description,category\nQA,Content URI check,NETWORK\n";
      try (ResponseBody body = ResponseBody.create(MediaType.parse("text/csv"), csv)) {
        FileTransferUtil.writeResponse(context, uri, body);
      }
      cached = FileTransferUtil.copyCsvToCache(context, uri);
      assertEquals(
          csv,
          new String(java.nio.file.Files.readAllBytes(cached.toPath()), StandardCharsets.UTF_8));
      try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
        out.write(new byte[2_000_001]);
      }
      try {
        FileTransferUtil.copyCsvToCache(context, uri);
        fail("Oversized CSV must be rejected");
      } catch (IOException expected) {
        assertTrue(expected.getMessage().contains("2 МБ"));
      }
    } finally {
      if (cached != null) cached.delete();
      resolver.delete(uri, null, null);
    }
  }
}
