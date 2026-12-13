package ru.mirea.itoutsource.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import ru.mirea.itoutsource.android.model.ApiModels.*;
import ru.mirea.itoutsource.android.ui.LoginActivity;

/** Run prepare(), force-stop the app process, then run restore() in a separate invocation. */
@RunWith(AndroidJUnit4.class)
public class SessionRestorationTest {
  @Test
  public void prepare() throws Exception {
    Assume.assumeTrue("prepare".equals(InstrumentationRegistry.getArguments().getString("phase")));
    ItOutsourceApp app =
        (ItOutsourceApp)
            InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
    String username = InstrumentationRegistry.getArguments().getString("username"),
        password = InstrumentationRegistry.getArguments().getString("password");
    Assume.assumeTrue(username != null && password != null);
    retrofit2.Response<AuthResponse> response =
        app.api().publicApi().login(new LoginRequest(username, password)).execute();
    assertTrue(response.isSuccessful());
    app.api().session().apply(response.body());
    assertTrue(app.api().session().hasRefreshToken());
    assertTrue(app.api().session().hasAccessToken());
  }

  @Test
  public void restore() throws Exception {
    Assume.assumeTrue("restore".equals(InstrumentationRegistry.getArguments().getString("phase")));
    ItOutsourceApp app =
        (ItOutsourceApp)
            InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
    assertNull(app.api().session().accessToken());
    assertTrue(app.api().session().hasRefreshToken());
    try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
      long until = System.currentTimeMillis() + 15000;
      boolean shown = false;
      while (System.currentTimeMillis() < until) {
        try {
          onView(withText("Заявки")).check(matches(isDisplayed()));
          shown = true;
          break;
        } catch (AssertionError | androidx.test.espresso.NoMatchingViewException e) {
          Thread.sleep(150);
        }
      }
      assertTrue("Main menu should open without re-entering the password", shown);
      assertNotNull(app.api().session().accessToken());
      InstrumentationRegistry.getInstrumentation().waitForIdleSync();
      Thread.sleep(800);
      android.graphics.Bitmap screenshot =
          InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
      if (screenshot != null)
        try (java.io.OutputStream out = app.openFileOutput("kr4-main.png", Context.MODE_PRIVATE)) {
          screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        }
    } finally {
      app.api().secureApi().logout().execute();
      app.api().session().clear();
    }
  }
}
