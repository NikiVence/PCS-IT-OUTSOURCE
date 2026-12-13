package ru.mirea.itoutsource.android;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.mirea.itoutsource.android.model.ApiModels.AuthResponse;
import ru.mirea.itoutsource.android.security.EncryptedTokenStore;
import ru.mirea.itoutsource.android.security.SessionManager;

@RunWith(AndroidJUnit4.class)
public class TokenStorageTest {
  @Test
  public void refreshSurvivesNewSessionButAccessDoesNotAndCiphertextIsNotPlaintext() {
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    EncryptedTokenStore store = new EncryptedTokenStore(context);
    try {
      AuthResponse auth = new AuthResponse();
      auth.accessToken = "synthetic-access";
      auth.refreshToken = "synthetic-refresh";
      SessionManager first = new SessionManager(store);
      first.apply(auth);
      String encrypted =
          context
              .getSharedPreferences("it_outsource_secure_session", Context.MODE_PRIVATE)
              .getString("refresh_ciphertext", null);
      assertNotNull(encrypted);
      assertFalse(encrypted.contains(auth.refreshToken));
      SessionManager second = new SessionManager(new EncryptedTokenStore(context));
      assertNull(second.accessToken());
      assertEquals(auth.refreshToken, second.refreshToken());
      second.clear();
      assertFalse(second.hasRefreshToken());
    } finally {
      store.clear();
    }
  }

  @Test
  public void corruptedCiphertextIsDiscarded() {
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    context
        .getSharedPreferences("it_outsource_secure_session", Context.MODE_PRIVATE)
        .edit()
        .putString("refresh_ciphertext", "corrupted")
        .commit();
    EncryptedTokenStore store = new EncryptedTokenStore(context);
    assertNull(store.load());
  }
}
