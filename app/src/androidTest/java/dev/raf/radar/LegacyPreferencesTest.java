package dev.raf.radar;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyPreferencesTest {
  @Test public void oldAnalyticsFlagsDoNotAddTabsAndSavedPointsSurviveRecreation() {
    ScreenTest.grantAccess();
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    Store store = new Store(context);
    store.prefs.edit().clear().putBoolean("experimentalStatistics",true).putBoolean("forecast",true)
        .putBoolean("widgetTrafficOfferedV1",true).putBoolean("autoUpdate",false)
        .putBoolean("sounds",false).putInt("accountId",1).putString("profileName","Fixture").commit();
    Point saved = new Point("legacy-keep","Старая точка",55.16,61.40,false);
    saved.threshold=250;
    saved.enabled=false;
    store.update(saved);
    try (ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
      scenario.onActivity(a->{
        assertEquals(3,a.navigation.getChildCount());
        a.navigation.getChildAt(1).performClick();
        assertEquals(1,a.currentTab);
      });
      scenario.recreate();
      scenario.onActivity(a->{
        assertEquals(3,a.navigation.getChildCount());
        assertEquals(1,a.currentTab);
        Point point=a.store.points().stream().filter(p->saved.id.equals(p.id)).findFirst().orElseThrow(AssertionError::new);
        assertEquals("Старая точка",point.name);
        assertEquals(250,point.threshold);
        assertFalse(point.enabled);
        assertTrue(a.store.prefs.getBoolean("experimentalStatistics",false));
      });
    } finally {store.prefs.edit().clear().commit();}
  }
}
