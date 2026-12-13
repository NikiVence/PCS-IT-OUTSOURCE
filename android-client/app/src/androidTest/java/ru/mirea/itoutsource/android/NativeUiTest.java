package ru.mirea.itoutsource.android;

import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import ru.mirea.itoutsource.android.ui.LoginActivity;

/** Opt-in UI smoke check against the local backend. */
@RunWith(AndroidJUnit4.class)
public class NativeUiTest {
  private void waitFor(org.hamcrest.Matcher<android.view.View> matcher) throws Exception {
    long end = System.currentTimeMillis() + 15000;
    AssertionError last = null;
    while (System.currentTimeMillis() < end) {
      try {
        onView(matcher).check(matches(isDisplayed()));
        return;
      } catch (AssertionError | androidx.test.espresso.NoMatchingViewException e) {
        last = new AssertionError("Expected view was not shown", e);
        Thread.sleep(150);
      }
    }
    throw last;
  }

  @Test
  public void loginMenuListsAndXmlFormRender() throws Exception {
    String username = InstrumentationRegistry.getArguments().getString("username"),
        password = InstrumentationRegistry.getArguments().getString("password");
    Assume.assumeTrue(username != null && password != null);
    ItOutsourceApp app =
        (ItOutsourceApp)
            InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
    app.api().session().clear();
    try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
      onView(withId(R.id.username)).perform(replaceText(username));
      onView(withId(R.id.password))
          .perform(
              replaceText(password), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
      onView(withId(R.id.login)).perform(click());
      waitFor(withText("Заявки"));
      onView(withText("Заявки")).perform(scrollTo(), click());
      waitFor(withId(R.id.list));
      waitFor(withText("Добавить"));
      onView(withText("Добавить")).perform(scrollTo(), click());
      waitFor(withId(R.id.req_title));
      onView(withId(R.id.req_title))
          .perform(
              replaceText("ab"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
      onView(withId(R.id.req_save)).perform(scrollTo(), click());
      waitFor(withText("Название: от 3 до 150 символов"));
      androidx.test.espresso.Espresso.pressBack();
      androidx.test.espresso.Espresso.pressBack();
      waitFor(withText("Категории"));
      onView(withText("Категории")).perform(scrollTo(), click());
      waitFor(withId(R.id.list));
      androidx.test.espresso.Espresso.pressBack();
      waitFor(withText("Статистика"));
      onView(withText("Статистика")).perform(scrollTo(), click());
      waitFor(withText("Обзор заявок"));
      androidx.test.espresso.Espresso.pressBack();
      waitFor(withText("Пользователи"));
      onView(withText("Пользователи")).perform(scrollTo(), click());
      waitFor(withId(R.id.list));
      androidx.test.espresso.Espresso.pressBack();
      waitFor(withText("Аудит"));
      onView(withText("Аудит")).perform(scrollTo(), click());
      waitFor(withId(R.id.list));
    } finally {
      app.api().session().clear();
    }
  }
}
